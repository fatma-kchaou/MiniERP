package tn.minierp.analytics.ai;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Détection d'anomalies par le « score z modifié » (méthode d'Iglewicz et Hoaglin), classe pure.
 *
 * Idée : on mesure à quelle distance chaque valeur se trouve du « centre » des données.
 * On utilise la MÉDIANE et l'écart absolu médian (MAD) au lieu de la moyenne et de l'écart-type :
 * ainsi, une valeur énorme ne fausse pas elle-même le calcul (méthode robuste).
 *
 *   score = 0,6745 × (valeur − médiane) / MAD
 *   |score| > seuil (3,5 conseillé)  ⇒  anomalie
 *   score > 0 : pic (ventes anormalement hautes) ; score < 0 : chute (anormalement basses)
 */
public final class AnomalyDetector {

    public static final double DEFAULT_THRESHOLD = 3.5;

    public record Point(String label, double value) {
    }

    public record Anomaly(String label, double value, double score, Direction direction) {
    }

    public enum Direction { PIC, CHUTE }

    public record Result(List<Anomaly> anomalies, double median, double mad, int analysed) {
    }

    private AnomalyDetector() {
    }

    public static Result detect(List<Point> points, double threshold) {
        if (threshold <= 0) {
            throw new IllegalArgumentException("Le seuil doit être positif");
        }
        if (points.size() < 3) {
            return new Result(List.of(), points.isEmpty() ? 0 : median(values(points)), 0, points.size());
        }
        double[] v = values(points);
        double median = median(v);
        double[] deviations = Arrays.stream(v).map(x -> Math.abs(x - median)).toArray();
        double mad = median(deviations);

        // Plus de la moitié des valeurs identiques : MAD = 0. On prend alors l'écart absolu MOYEN (variante IBM).
        double scale;
        if (mad > 0) {
            scale = mad / 0.6745;
        } else {
            double meanAd = Arrays.stream(deviations).average().orElse(0);
            scale = meanAd * 1.253314;
        }
        List<Anomaly> anomalies = new ArrayList<>();
        if (scale > 0) {
            for (Point p : points) {
                double score = (p.value() - median) / scale;
                if (Math.abs(score) > threshold) {
                    anomalies.add(new Anomaly(p.label(), p.value(), score, score > 0 ? Direction.PIC : Direction.CHUTE));
                }
            }
        }
        return new Result(anomalies, median, mad, points.size());
    }

    public static double median(double[] values) {
        double[] s = values.clone();
        Arrays.sort(s);
        int n = s.length;
        if (n == 0) {
            return 0;
        }
        return n % 2 == 1 ? s[n / 2] : (s[n / 2 - 1] + s[n / 2]) / 2;
    }

    private static double[] values(List<Point> points) {
        return points.stream().mapToDouble(Point::value).toArray();
    }
}
