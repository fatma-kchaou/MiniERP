package tn.minierp.analytics.ai;

/**
 * Régression linéaire par la méthode des moindres carrés : y = intercept + slope × x.
 * C'est le « modèle » appris à partir de l'historique (apprentissage supervisé le plus simple).
 *
 * @param intercept   valeur de départ (x = 0)
 * @param slope       pente : variation moyenne de y quand x augmente de 1 (ici : par jour)
 * @param r2          coefficient de détermination (0 = la droite n'explique rien, 1 = parfait)
 * @param residualStd écart-type des erreurs (sert à l'intervalle de confiance)
 */
public record LinearTrend(double intercept, double slope, double r2, double residualStd) {

    /** Apprend la droite à partir des points (x[i], y[i]). Il faut au moins 2 points d'abscisses différentes. */
    public static LinearTrend fit(double[] x, double[] y) {
        if (x.length != y.length || x.length < 2) {
            throw new IllegalArgumentException("Il faut au moins 2 points pour une tendance");
        }
        int n = x.length;
        double mx = mean(x), my = mean(y);
        double sxy = 0, sxx = 0;
        for (int i = 0; i < n; i++) {
            sxy += (x[i] - mx) * (y[i] - my);
            sxx += (x[i] - mx) * (x[i] - mx);
        }
        if (sxx == 0) {
            throw new IllegalArgumentException("Les points doivent avoir des abscisses différentes");
        }
        double slope = sxy / sxx;
        double intercept = my - slope * mx;

        double sse = 0, sst = 0;
        for (int i = 0; i < n; i++) {
            double err = y[i] - (intercept + slope * x[i]);
            sse += err * err;
            sst += (y[i] - my) * (y[i] - my);
        }
        double r2 = sst == 0 ? 1.0 : Math.max(0, 1 - sse / sst);
        double residualStd = n > 2 ? Math.sqrt(sse / (n - 2)) : 0;   // n - 2 : deux paramètres estimés
        return new LinearTrend(intercept, slope, r2, residualStd);
    }

    public double predict(double x) {
        return intercept + slope * x;
    }

    static double mean(double[] v) {
        double s = 0;
        for (double d : v) {
            s += d;
        }
        return v.length == 0 ? 0 : s / v.length;
    }
}
