package tn.minierp.analytics.ai;

import org.junit.jupiter.api.Test;
import tn.minierp.analytics.ai.AnomalyDetector.Direction;
import tn.minierp.analytics.ai.AnomalyDetector.Point;
import tn.minierp.analytics.ai.AnomalyDetector.Result;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Tests de la détection d'anomalies (score z modifié). */
class AnomalyDetectorTest {

    private static List<Point> normalDays() {
        List<Point> pts = new ArrayList<>();
        double[] values = {1000, 1050, 980, 1020, 990, 1010, 1040, 970, 1005, 1030};
        for (int i = 0; i < values.length; i++) {
            pts.add(new Point("J" + i, values[i]));
        }
        return pts;
    }

    @Test
    void detecteUnPicEtUneChute() {
        List<Point> pts = normalDays();
        pts.add(new Point("PIC", 3000));
        pts.add(new Point("CHUTE", 100));
        Result r = AnomalyDetector.detect(pts, AnomalyDetector.DEFAULT_THRESHOLD);
        assertThat(r.anomalies()).extracting(AnomalyDetector.Anomaly::label).containsExactlyInAnyOrder("PIC", "CHUTE");
        assertThat(r.anomalies()).filteredOn(a -> a.label().equals("PIC"))
                .allSatisfy(a -> assertThat(a.direction()).isEqualTo(Direction.PIC));
        assertThat(r.anomalies()).filteredOn(a -> a.label().equals("CHUTE"))
                .allSatisfy(a -> assertThat(a.direction()).isEqualTo(Direction.CHUTE));
    }

    @Test
    void aucuneAnomalieSurDesJoursNormaux() {
        assertThat(AnomalyDetector.detect(normalDays(), AnomalyDetector.DEFAULT_THRESHOLD).anomalies()).isEmpty();
    }

    @Test
    void unPicNeFaussePasLaMediane() {
        List<Point> pts = normalDays();
        pts.add(new Point("PIC", 1_000_000));
        Result r = AnomalyDetector.detect(pts, AnomalyDetector.DEFAULT_THRESHOLD);
        assertThat(r.median()).isBetween(990.0, 1040.0);   // la moyenne, elle, dépasserait 90 000
        assertThat(r.anomalies()).hasSize(1);
    }

    @Test
    void valeursIdentiquesSansErreur() {
        List<Point> pts = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            pts.add(new Point("J" + i, 500));
        }
        assertThat(AnomalyDetector.detect(pts, AnomalyDetector.DEFAULT_THRESHOLD).anomalies()).isEmpty();
        pts.add(new Point("PIC", 5000));
        assertThat(AnomalyDetector.detect(pts, AnomalyDetector.DEFAULT_THRESHOLD).anomalies()).hasSize(1);
    }
}
