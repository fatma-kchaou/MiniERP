package tn.minierp.analytics.ai;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Prévision du chiffre d'affaires journalier (classe pure, sans Spring : facile à tester).
 *
 * Modèle « tendance × saisonnalité hebdomadaire » (décomposition classique des séries temporelles) :
 *   1. saisonnalité : pour chaque jour de la semaine, un facteur (ex. samedi = 1,4 : on vend 40 % de plus
 *      le samedi que la tendance), calculé après avoir retiré la tendance ;
 *   2. on retire la saisonnalité (valeur / facteur), puis on apprend une droite de tendance (régression linéaire) ;
 *   3. prévision = tendance prolongée × facteur du jour de la semaine ;
 *   4. intervalle à 95 % : prévision ± 1,96 × écart-type des erreurs passées ;
 *   5. évaluation honnête (backtest) : on cache les 7 derniers jours, on les prévoit, on mesure l'erreur.
 */
public final class SalesForecaster {

    /** Moins de 7 jours d'historique : impossible d'estimer quoi que ce soit de fiable. */
    public static final int MIN_HISTORY_DAYS = 7;
    /** Il faut au moins 2 semaines pour estimer la saisonnalité hebdomadaire. */
    public static final int MIN_DAYS_FOR_SEASONALITY = 14;
    static final int BACKTEST_DAYS = 7;
    private static final double Z_95 = 1.96;

    public record DayValue(LocalDate date, double value) {
    }

    public record ForecastPoint(LocalDate date, double predicted, double lower, double upper) {
    }

    /**
     * @param backtestMape erreur moyenne en % sur les 7 derniers jours cachés (null si historique trop court)
     */
    public record Forecast(List<ForecastPoint> points, double trendPerDay, double r2, boolean weeklySeasonality,
                           Map<DayOfWeek, Double> weeklyFactors, Double backtestMape, String method) {

        public double total() {
            return points.stream().mapToDouble(ForecastPoint::predicted).sum();
        }
    }

    private SalesForecaster() {
    }

    /**
     * @param history jours consécutifs, du plus ancien au plus récent (les jours sans vente valent 0)
     * @param horizon nombre de jours à prévoir après le dernier jour de l'historique
     */
    public static Forecast forecast(List<DayValue> history, int horizon) {
        if (horizon < 1) {
            throw new IllegalArgumentException("L'horizon doit être d'au moins 1 jour");
        }
        if (history.size() < MIN_HISTORY_DAYS || history.stream().filter(d -> d.value() > 0).count() < 3) {
            throw new InsufficientDataException("Pas assez d'historique : il faut au moins " + MIN_HISTORY_DAYS
                    + " jours, dont 3 jours avec des ventes (reçu : " + history.size() + " jours)");
        }
        Model model = train(history);
        LocalDate last = history.get(history.size() - 1).date();
        int n = history.size();
        List<ForecastPoint> points = new ArrayList<>();
        for (int h = 1; h <= horizon; h++) {
            LocalDate day = last.plusDays(h);
            double factor = model.factors.get(day.getDayOfWeek());
            double predicted = Math.max(0, model.trend.predict(n - 1 + h)) * factor;
            double margin = Z_95 * model.trend.residualStd() * factor;
            points.add(new ForecastPoint(day, predicted, Math.max(0, predicted - margin), predicted + margin));
        }
        Double mape = n >= MIN_HISTORY_DAYS + BACKTEST_DAYS ? backtest(history) : null;
        String method = model.seasonal
                ? "Régression linéaire sur la tendance × saisonnalité hebdomadaire"
                : "Régression linéaire sur la tendance (moins de 14 jours : sans saisonnalité)";
        return new Forecast(points, model.trend.slope(), model.trend.r2(), model.seasonal, model.factors, mape, method);
    }

    // ------------------------------------------------------------------------------------------------

    private record Model(LinearTrend trend, Map<DayOfWeek, Double> factors, boolean seasonal) {
    }

    private static Model train(List<DayValue> history) {
        boolean seasonal = history.size() >= MIN_DAYS_FOR_SEASONALITY;
        Map<DayOfWeek, Double> factors = seasonal ? weeklyFactors(history) : neutralFactors();

        // Points utilisés pour la tendance : valeurs désaisonnalisées (un jour toujours fermé, facteur 0, est ignoré)
        List<double[]> pts = new ArrayList<>();
        for (int i = 0; i < history.size(); i++) {
            double f = factors.get(history.get(i).date().getDayOfWeek());
            if (f > 0) {
                pts.add(new double[]{i, history.get(i).value() / f});
            }
        }
        double[] x = pts.stream().mapToDouble(p -> p[0]).toArray();
        double[] y = pts.stream().mapToDouble(p -> p[1]).toArray();
        LinearTrend deseasonalized = LinearTrend.fit(x, y);

        // Erreurs mesurées sur les vraies valeurs (avec la saisonnalité) pour l'intervalle de confiance
        double sse = 0;
        double sst = 0;
        double mean = history.stream().mapToDouble(DayValue::value).average().orElse(0);
        for (int i = 0; i < history.size(); i++) {
            double f = factors.get(history.get(i).date().getDayOfWeek());
            double fitted = Math.max(0, deseasonalized.predict(i)) * f;
            double v = history.get(i).value();
            sse += (v - fitted) * (v - fitted);
            sst += (v - mean) * (v - mean);
        }
        int n = history.size();
        double residualStd = Math.sqrt(sse / Math.max(1, n - 2));
        double r2 = sst == 0 ? 1.0 : Math.max(0, 1 - sse / sst);
        LinearTrend trend = new LinearTrend(deseasonalized.intercept(), deseasonalized.slope(), r2, residualStd);
        return new Model(trend, factors, seasonal);
    }

    /**
     * Facteur de chaque jour de la semaine, calculé SANS la tendance (décomposition multiplicative) :
     * on apprend d'abord une droite sur les valeurs brutes, puis pour chaque jour on regarde le rapport
     * « valeur réelle / valeur de la droite ». Le facteur d'un jour = médiane de ses rapports (moyenne des 7 = 1).
     */
    public static Map<DayOfWeek, Double> weeklyFactors(List<DayValue> history) {
        int n = history.size();
        double[] x = new double[n];
        double[] y = new double[n];
        for (int i = 0; i < n; i++) {
            x[i] = i;
            y[i] = history.get(i).value();
        }
        LinearTrend raw = LinearTrend.fit(x, y);
        Map<DayOfWeek, List<Double>> ratios = new EnumMap<>(DayOfWeek.class);
        for (int i = 0; i < n; i++) {
            double base = raw.predict(i);
            if (base > 0) {
                ratios.computeIfAbsent(history.get(i).date().getDayOfWeek(), d -> new ArrayList<>()).add(y[i] / base);
            }
        }
        // MÉDIANE des rapports (pas la moyenne) : un seul jour exceptionnel ne change pas le facteur de son jour
        Map<DayOfWeek, Double> factors = new EnumMap<>(DayOfWeek.class);
        for (DayOfWeek d : DayOfWeek.values()) {
            List<Double> r = ratios.get(d);
            factors.put(d, r == null || r.isEmpty() ? 1.0
                    : AnomalyDetector.median(r.stream().mapToDouble(Double::doubleValue).toArray()));
        }
        double mean = factors.values().stream().mapToDouble(Double::doubleValue).average().orElse(1);
        if (mean > 0) {
            factors.replaceAll((d, f) -> f / mean);
        }
        return factors;
    }

    private static Map<DayOfWeek, Double> neutralFactors() {
        Map<DayOfWeek, Double> factors = new EnumMap<>(DayOfWeek.class);
        for (DayOfWeek d : DayOfWeek.values()) {
            factors.put(d, 1.0);
        }
        return factors;
    }

    /** Cache les 7 derniers jours, les prévoit avec le reste, renvoie l'erreur moyenne absolue en % (MAPE). */
    static Double backtest(List<DayValue> history) {
        int cut = history.size() - BACKTEST_DAYS;
        List<DayValue> train = history.subList(0, cut);
        if (train.stream().filter(d -> d.value() > 0).count() < 3) {
            return null;
        }
        List<ForecastPoint> predicted = forecastWithoutBacktest(train, BACKTEST_DAYS);
        double sum = 0;
        int count = 0;
        for (int i = 0; i < BACKTEST_DAYS; i++) {
            double actual = history.get(cut + i).value();
            if (actual > 0) {                    // pas de pourcentage d'erreur sur un jour à 0
                sum += Math.abs(actual - predicted.get(i).predicted()) / actual;
                count++;
            }
        }
        return count == 0 ? null : 100 * sum / count;
    }

    private static List<ForecastPoint> forecastWithoutBacktest(List<DayValue> history, int horizon) {
        Model model = train(history);
        LocalDate last = history.get(history.size() - 1).date();
        List<ForecastPoint> points = new ArrayList<>();
        for (int h = 1; h <= horizon; h++) {
            LocalDate day = last.plusDays(h);
            double p = Math.max(0, model.trend.predict(history.size() - 1 + h)) * model.factors.get(day.getDayOfWeek());
            points.add(new ForecastPoint(day, p, p, p));
        }
        return points;
    }

    /** Levée quand l'historique ne permet pas une prévision (REST 422, gRPC FAILED_PRECONDITION). */
    public static class InsufficientDataException extends RuntimeException {
        public InsufficientDataException(String message) {
            super(message);
        }
    }
}
