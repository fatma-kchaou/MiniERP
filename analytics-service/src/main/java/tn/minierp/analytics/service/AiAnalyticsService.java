package tn.minierp.analytics.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.minierp.analytics.ai.AnomalyDetector;
import tn.minierp.analytics.ai.SalesForecaster;
import tn.minierp.analytics.ai.SalesForecaster.DayValue;
import tn.minierp.analytics.domain.SaleRecord;
import tn.minierp.analytics.dto.AiDtos.*;
import tn.minierp.analytics.exception.BusinessException;
import tn.minierp.analytics.repository.SaleRecordRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Partie IA d'analytics-service : transforme les ventes enregistrées en série temporelle,
 * puis applique les modèles de tendance / saisonnalité (SalesForecaster) et de détection d'anomalies (AnomalyDetector).
 * Utilisée à la fois par l'API REST (AiController) et par le serveur gRPC (AnalyticsGrpcService).
 */
@Service
public class AiAnalyticsService {

    private static final Logger log = LoggerFactory.getLogger(AiAnalyticsService.class);
    private static final Locale FR = Locale.FRENCH;
    static final int MAX_RANGE_DAYS = 366;

    private final SaleRecordRepository records;
    private final ZoneId zone;

    public AiAnalyticsService(SaleRecordRepository records, @Value("${ANALYTICS_ZONE:Africa/Tunis}") String zone) {
        this.records = records;
        this.zone = ZoneId.of(zone);
    }

    // ============================== Prévision ==============================

    /**
     * @param horizon     jours à prévoir (1 à 30), à partir d'aujourd'hui
     * @param historyDays jours d'historique utilisés (7 à 365), jusqu'à hier (la journée en cours est incomplète)
     */
    @Transactional(readOnly = true)
    public ForecastResponse forecast(int horizon, int historyDays) {
        check(horizon >= 1 && horizon <= 30, "days doit être entre 1 et 30");
        check(historyDays >= SalesForecaster.MIN_HISTORY_DAYS && historyDays <= 365, "history doit être entre 7 et 365");
        LocalDate to = today().minusDays(1);
        LocalDate from = to.minusDays(historyDays - 1L);
        List<DayValue> history = dailyRevenue(from, to);
        int cleaned = countAnomalies(history);
        SalesForecaster.Forecast f = runForecast(withoutAnomalies(history), horizon);

        Map<String, Double> factors = new LinkedHashMap<>();
        f.weeklyFactors().forEach((d, v) -> factors.put(dayName(d), round(v, 2)));
        List<ForecastPoint> points = f.points().stream()
                .map(p -> new ForecastPoint(p.date(), dayName(p.date().getDayOfWeek()),
                        money(p.predicted()), money(p.lower()), money(p.upper())))
                .toList();
        log.info("IA prévision : {} jours d'historique ({} → {}), {} jours prévus, total {}", historyDays, from, to,
                horizon, money(f.total()));
        String method = f.method() + (cleaned > 0 ? " ; " + cleaned + " journée(s) anormale(s) remplacée(s) avant l'apprentissage" : "");
        return new ForecastResponse(from, to, horizon, method, money(f.trendPerDay()), round(f.r2(), 3),
                f.backtestMape() == null ? null : round(f.backtestMape(), 1), factors, money(f.total()), points);
    }

    // ============================== Anomalies ==============================

    @Transactional(readOnly = true)
    public AnomalyResponse anomalies(LocalDate from, LocalDate to, double threshold) {
        LocalDate end = to == null ? today().minusDays(1) : to;
        LocalDate start = from == null ? end.minusDays(29) : from;
        checkRange(start, end);
        check(threshold >= 1 && threshold <= 10, "threshold doit être entre 1 et 10 (3,5 conseillé)");

        List<DayValue> days = dailyRevenue(start, end);
        AnomalyDetector.Result byDay = detectDays(days, threshold);

        List<SaleRecord> sales = salesBetween(start, end);
        AnomalyDetector.Result bySale = AnomalyDetector.detect(sales.stream()
                .map(s -> new AnomalyDetector.Point(s.getInvoiceNumber(), s.getTotalTtc().doubleValue())).toList(), threshold);

        log.info("IA anomalies {} → {} : {} journée(s), {} vente(s) anormale(s)", start, end,
                byDay.anomalies().size(), bySale.anomalies().size());
        return new AnomalyResponse(start, end, threshold, money(byDay.median()), byDay.analysed(), toDto(byDay),
                money(bySale.median()), bySale.analysed(), toDto(bySale));
    }

    // ============================== Synthèse ==============================

    @Transactional(readOnly = true)
    public InsightsResponse insights(int historyDays) {
        check(historyDays >= 14 && historyDays <= 365, "history doit être entre 14 et 365");
        LocalDate to = today().minusDays(1);
        LocalDate from = to.minusDays(historyDays - 1L);
        List<DayValue> days = dailyRevenue(from, to);
        List<String> messages = new ArrayList<>();

        double total = days.stream().mapToDouble(DayValue::value).sum();
        long count = salesBetween(from, to).size();
        double perDay = total / days.size();
        messages.add(String.format(FR, "Sur les %d derniers jours : %d ventes, %,.3f TND TTC, soit %,.3f TND par jour en moyenne.",
                historyDays, count, total, perDay));

        // Évolution : 7 derniers jours comparés aux 7 précédents (journées anormales remplacées, pour ne pas fausser)
        List<DayValue> cleaned = withoutAnomalies(days);
        double last7 = cleaned.subList(cleaned.size() - 7, cleaned.size()).stream().mapToDouble(DayValue::value).sum();
        double prev7 = cleaned.subList(cleaned.size() - 14, cleaned.size() - 7).stream().mapToDouble(DayValue::value).sum();
        Double wow = prev7 > 0 ? round(100 * (last7 - prev7) / prev7, 1) : null;
        if (wow != null) {
            messages.add(String.format(FR, "Tendance : les ventes %s de %.1f %% (7 derniers jours comparés aux 7 précédents, hors journées anormales).",
                    wow >= 0 ? "augmentent" : "baissent", Math.abs(wow)));
        }

        // Prévision et saisonnalité
        String best = null;
        String weakest = null;
        BigDecimal next7 = null;
        try {
            SalesForecaster.Forecast f = SalesForecaster.forecast(cleaned, 7);
            next7 = money(f.total());
            if (f.weeklySeasonality()) {
                Map.Entry<DayOfWeek, Double> max = Collections.max(f.weeklyFactors().entrySet(), Map.Entry.comparingByValue());
                Map.Entry<DayOfWeek, Double> min = Collections.min(f.weeklyFactors().entrySet(), Map.Entry.comparingByValue());
                best = dayName(max.getKey());
                weakest = dayName(min.getKey());
                messages.add(String.format(FR, "Meilleur jour : %s (%+.0f %% par rapport à un jour moyen). Jour le plus faible : %s (%+.0f %%).",
                        best, 100 * (max.getValue() - 1), weakest, 100 * (min.getValue() - 1)));
            }
            String quality = f.backtestMape() == null ? ""
                    : String.format(FR, " (erreur moyenne du modèle sur les 7 derniers jours : %.1f %%)", f.backtestMape());
            messages.add(String.format(FR, "Prévision des 7 prochains jours : %,.3f TND TTC%s.", f.total(), quality));
        } catch (SalesForecaster.InsufficientDataException e) {
            messages.add("Prévision impossible : " + e.getMessage() + ".");
        }

        // Anomalies
        AnomalyDetector.Result anomalies = detectDays(days, AnomalyDetector.DEFAULT_THRESHOLD);
        if (anomalies.anomalies().isEmpty()) {
            messages.add("Aucune journée anormale détectée.");
        } else {
            StringBuilder sb = new StringBuilder(anomalies.anomalies().size() + " journée(s) anormale(s) : ");
            anomalies.anomalies().forEach(a -> sb.append(String.format(FR, "%s (%s, %,.3f TND) ; ", a.label(),
                    a.direction() == AnomalyDetector.Direction.PIC ? "pic" : "chute", a.value())));
            messages.add(sb.substring(0, sb.length() - 3) + ". À vérifier : promotion, erreur de saisie, fermeture… ?");
        }
        return new InsightsResponse(from, to, count, money(total), money(perDay), wow, best, weakest, next7,
                anomalies.anomalies().size(), messages);
    }

    // ============================== Données de démonstration ==============================

    /**
     * Crée un historique réaliste (tendance + effet du jour de la semaine + bruit + 2 anomalies) pour montrer l'IA.
     * Les ventes de démo ont un sale_id NÉGATIF et une facture « DEMO-… » : elles ne touchent pas les vraies ventes.
     */
    @Transactional
    public DemoDataResponse seedDemo(int days) {
        check(days >= 14 && days <= 365, "days doit être entre 14 et 365");
        records.deleteBySaleIdLessThan(0L);
        Random rnd = new Random(42);                                    // graine fixe : mêmes données à chaque fois
        double[] weekday = {0.90, 0.95, 1.00, 1.00, 1.15, 1.45, 0.55};  // lundi … dimanche
        LocalDate first = today().minusDays(days);
        List<SaleRecord> batch = new ArrayList<>();
        for (int i = 0; i < days; i++) {
            LocalDate day = first.plusDays(i);
            double target = (1500 + 5.0 * i) * weekday[day.getDayOfWeek().getValue() - 1] * (1 + 0.16 * (rnd.nextDouble() - 0.5));
            if (i == days - 10) {
                target *= 2.8;                                          // pic (ex. grosse commande)
            }
            if (i == days - 25 && days >= 25) {
                target *= 0.15;                                         // chute (ex. panne de caisse)
            }
            int n = 4 + rnd.nextInt(7);
            double[] w = new double[n];
            double sw = 0;
            for (int k = 0; k < n; k++) {
                w[k] = 0.5 + rnd.nextDouble();
                sw += w[k];
            }
            for (int k = 0; k < n; k++) {
                BigDecimal ttc = money(Math.max(2, target * w[k] / sw));
                BigDecimal ht = ttc.subtract(BigDecimal.ONE).divide(new BigDecimal("1.19"), 3, RoundingMode.HALF_UP);
                SaleRecord r = new SaleRecord();
                r.setSaleId(-(i * 100L + k + 1));
                r.setInvoiceNumber(String.format("DEMO-%s-%02d", day.toString().replace("-", ""), k + 1));
                r.setTotalTtc(ttc);
                r.setTotalHt(ht);
                r.setTotalTva(ttc.subtract(BigDecimal.ONE).subtract(ht));
                r.setSaleDate(day.atTime(9 + k, 15).atZone(zone).toInstant());
                batch.add(r);
            }
        }
        records.saveAll(batch);
        log.info("IA : {} ventes de démonstration créées sur {} jours", batch.size(), days);
        return new DemoDataResponse(days, batch.size(), "Données de démonstration créées (sale_id négatif, factures DEMO-…)");
    }

    @Transactional
    public DemoDataResponse clearDemo() {
        long deleted = records.deleteBySaleIdLessThan(0L);
        return new DemoDataResponse(0, deleted, "Données de démonstration supprimées (les vraies ventes sont conservées)");
    }

    // ============================== Outils ==============================

    /**
     * Nettoyage avant l'apprentissage : une journée anormale (grosse commande exceptionnelle, panne…) fausserait
     * la tendance. On la remplace par la médiane des autres jours du même jour de la semaine.
     */
    List<DayValue> withoutAnomalies(List<DayValue> days) {
        if (days.size() < SalesForecaster.MIN_DAYS_FOR_SEASONALITY) {
            return days;
        }
        Set<String> anomalous = new HashSet<>();
        detectDays(days, AnomalyDetector.DEFAULT_THRESHOLD).anomalies().forEach(a -> anomalous.add(a.label()));
        if (anomalous.isEmpty()) {
            return days;
        }
        List<DayValue> cleaned = new ArrayList<>();
        for (DayValue d : days) {
            if (anomalous.contains(d.date().toString())) {
                double[] same = days.stream()
                        .filter(o -> o.date().getDayOfWeek() == d.date().getDayOfWeek() && !anomalous.contains(o.date().toString()))
                        .mapToDouble(DayValue::value).toArray();
                cleaned.add(new DayValue(d.date(), same.length == 0 ? d.value() : AnomalyDetector.median(same)));
            } else {
                cleaned.add(d);
            }
        }
        return cleaned;
    }

    private int countAnomalies(List<DayValue> days) {
        return days.size() < SalesForecaster.MIN_DAYS_FOR_SEASONALITY ? 0
                : detectDays(days, AnomalyDetector.DEFAULT_THRESHOLD).anomalies().size();
    }

    /**
     * Journées anormales EN TENANT COMPTE du jour de la semaine : un samedi chargé est normal.
     * On compare chaque jour à ce qu'on attend pour CE jour de la semaine (valeur / facteur hebdomadaire),
     * puis on applique le score z robuste. La valeur renvoyée reste le vrai chiffre d'affaires du jour.
     */
    private static AnomalyDetector.Result detectDays(List<DayValue> days, double threshold) {
        Map<DayOfWeek, Double> factors = days.size() >= SalesForecaster.MIN_DAYS_FOR_SEASONALITY
                && days.stream().anyMatch(d -> d.value() > 0) ? SalesForecaster.weeklyFactors(days) : null;
        Map<String, Double> real = new HashMap<>();
        List<AnomalyDetector.Point> points = new ArrayList<>();
        for (DayValue d : days) {
            double f = factors == null ? 1.0 : Math.max(0.05, factors.get(d.date().getDayOfWeek()));
            points.add(new AnomalyDetector.Point(d.date().toString(), d.value() / f));
            real.put(d.date().toString(), d.value());
        }
        AnomalyDetector.Result r = AnomalyDetector.detect(points, threshold);
        List<AnomalyDetector.Anomaly> withRealValues = r.anomalies().stream()
                .map(a -> new AnomalyDetector.Anomaly(a.label(), real.get(a.label()), a.score(), a.direction())).toList();
        double median = AnomalyDetector.median(days.stream().mapToDouble(DayValue::value).toArray());
        return new AnomalyDetector.Result(withRealValues, median, r.mad(), r.analysed());
    }

    /** Chiffre d'affaires TTC de chaque jour de la période (0 pour un jour sans vente). */
    List<DayValue> dailyRevenue(LocalDate from, LocalDate to) {
        Map<LocalDate, Double> sums = new TreeMap<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            sums.put(d, 0.0);
        }
        for (SaleRecord r : salesBetween(from, to)) {
            sums.merge(r.getSaleDate().atZone(zone).toLocalDate(), r.getTotalTtc().doubleValue(), Double::sum);
        }
        return sums.entrySet().stream().map(e -> new DayValue(e.getKey(), e.getValue())).toList();
    }

    private List<SaleRecord> salesBetween(LocalDate from, LocalDate to) {
        Instant start = from.atStartOfDay(zone).toInstant();
        Instant end = to.plusDays(1).atStartOfDay(zone).toInstant();
        return records.findBySaleDateGreaterThanEqualAndSaleDateLessThanOrderBySaleDateAsc(start, end).stream()
                .filter(r -> r.getTotalTtc() != null).toList();
    }

    private static SalesForecaster.Forecast runForecast(List<DayValue> history, int horizon) {
        try {
            return SalesForecaster.forecast(history, horizon);
        } catch (SalesForecaster.InsufficientDataException e) {
            throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY,
                    e.getMessage() + ". Astuce : POST /api/v1/analytics/ai/demo-data crée un historique de démonstration.");
        }
    }

    private static List<Anomaly> toDto(AnomalyDetector.Result r) {
        return r.anomalies().stream()
                .map(a -> new Anomaly(a.label(), money(a.value()), round(a.score(), 2), a.direction().name())).toList();
    }

    private static void checkRange(LocalDate from, LocalDate to) {
        check(!from.isAfter(to), "from doit être avant to");
        check(ChronoUnit.DAYS.between(from, to) < MAX_RANGE_DAYS, "La période ne doit pas dépasser 366 jours");
    }

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, message);
        }
    }

    private LocalDate today() {
        return LocalDate.now(zone);
    }

    private static String dayName(DayOfWeek d) {
        return d.getDisplayName(TextStyle.FULL, FR);
    }

    private static BigDecimal money(double v) {
        return BigDecimal.valueOf(v).setScale(3, RoundingMode.HALF_UP);
    }

    private static double round(double v, int decimals) {
        return BigDecimal.valueOf(v).setScale(decimals, RoundingMode.HALF_UP).doubleValue();
    }
}
