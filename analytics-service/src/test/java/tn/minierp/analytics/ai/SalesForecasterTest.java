package tn.minierp.analytics.ai;

import org.junit.jupiter.api.Test;
import tn.minierp.analytics.ai.SalesForecaster.DayValue;
import tn.minierp.analytics.ai.SalesForecaster.Forecast;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/** Tests de la logique de prévision (sans Spring, sans base de données). */
class SalesForecasterTest {

    private static final LocalDate START = LocalDate.of(2026, 9, 7); // un lundi

    private static List<DayValue> series(int days, java.util.function.IntToDoubleFunction f) {
        List<DayValue> list = new ArrayList<>();
        for (int i = 0; i < days; i++) {
            list.add(new DayValue(START.plusDays(i), f.applyAsDouble(i)));
        }
        return list;
    }

    @Test
    void regressionRetrouveUneDroiteParfaite() {
        LinearTrend t = LinearTrend.fit(new double[]{0, 1, 2, 3}, new double[]{10, 12, 14, 16});
        assertThat(t.slope()).isCloseTo(2.0, within(1e-9));
        assertThat(t.intercept()).isCloseTo(10.0, within(1e-9));
        assertThat(t.r2()).isCloseTo(1.0, within(1e-9));
    }

    @Test
    void prolongeUneCroissanceReguliere() {
        Forecast f = SalesForecaster.forecast(series(28, i -> 1000 + 10 * i), 7);
        assertThat(f.points()).hasSize(7);
        assertThat(f.trendPerDay()).isCloseTo(10.0, within(0.5));
        // jour 28 (le lendemain du dernier) : 1000 + 10 × 28 = 1280
        assertThat(f.points().get(0).predicted()).isCloseTo(1280.0, within(15.0));
        assertThat(f.points().get(0).date()).isEqualTo(START.plusDays(28));
        assertThat(f.backtestMape()).isNotNull().isLessThan(5.0);
    }

    @Test
    void apprendQueLeSamediVendPlus() {
        // 1000 par jour, mais 2000 le samedi : le modèle doit le retrouver
        Forecast f = SalesForecaster.forecast(
                series(42, i -> START.plusDays(i).getDayOfWeek() == DayOfWeek.SATURDAY ? 2000 : 1000), 7);
        assertThat(f.weeklySeasonality()).isTrue();
        assertThat(f.weeklyFactors().get(DayOfWeek.SATURDAY)).isGreaterThan(f.weeklyFactors().get(DayOfWeek.MONDAY));
        double samedi = f.points().stream().filter(p -> p.date().getDayOfWeek() == DayOfWeek.SATURDAY)
                .findFirst().orElseThrow().predicted();
        double lundi = f.points().stream().filter(p -> p.date().getDayOfWeek() == DayOfWeek.MONDAY)
                .findFirst().orElseThrow().predicted();
        assertThat(samedi).isCloseTo(2000.0, within(50.0));
        assertThat(lundi).isCloseTo(1000.0, within(50.0));
    }

    @Test
    void neDonneJamaisUnChiffreNegatif() {
        Forecast f = SalesForecaster.forecast(series(14, i -> Math.max(0, 1300 - 100 * i)), 7);
        assertThat(f.points()).allSatisfy(p -> {
            assertThat(p.predicted()).isGreaterThanOrEqualTo(0);
            assertThat(p.lower()).isGreaterThanOrEqualTo(0);
        });
    }

    @Test
    void refuseUnHistoriqueTropCourt() {
        assertThatThrownBy(() -> SalesForecaster.forecast(series(5, i -> 100), 7))
                .isInstanceOf(SalesForecaster.InsufficientDataException.class);
        assertThatThrownBy(() -> SalesForecaster.forecast(series(30, i -> 0), 7))
                .isInstanceOf(SalesForecaster.InsufficientDataException.class);
    }
}
