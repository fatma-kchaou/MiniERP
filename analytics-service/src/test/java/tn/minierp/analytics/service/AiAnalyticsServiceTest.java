package tn.minierp.analytics.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.minierp.analytics.domain.SaleRecord;
import tn.minierp.analytics.dto.AiDtos.AnomalyResponse;
import tn.minierp.analytics.dto.AiDtos.ForecastResponse;
import tn.minierp.analytics.exception.BusinessException;
import tn.minierp.analytics.repository.SaleRecordRepository;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Service IA avec une base simulée (Mockito) : 56 jours de ventes, samedis forts, un vrai pic. */
class AiAnalyticsServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Africa/Tunis");
    private final SaleRecordRepository repo = mock(SaleRecordRepository.class);
    private final AiAnalyticsService ai = new AiAnalyticsService(repo, ZONE.getId());
    private LocalDate pic;

    @BeforeEach
    void historique() {
        LocalDate today = LocalDate.now(ZONE);
        List<SaleRecord> list = new ArrayList<>();
        pic = today.minusDays(12);
        long id = 1;
        for (LocalDate d = today.minusDays(56); d.isBefore(today); d = d.plusDays(1)) {
            double value = d.getDayOfWeek() == DayOfWeek.SATURDAY ? 2000 : 1000;
            value += (id % 3) * 10;                              // petite variation
            if (d.equals(pic)) {
                value = 9000;                                    // vrai pic
            }
            SaleRecord r = new SaleRecord();
            r.setSaleId(id++);
            r.setInvoiceNumber("FAC-" + d);
            r.setTotalTtc(BigDecimal.valueOf(value));
            r.setSaleDate(d.atTime(10, 0).atZone(ZONE).toInstant());
            list.add(r);
        }
        when(repo.findBySaleDateGreaterThanEqualAndSaleDateLessThanOrderBySaleDateAsc(any(), any())).thenReturn(list);
    }

    @Test
    void unSamediChargeNEstPasUneAnomalieMaisLePicOui() {
        AnomalyResponse r = ai.anomalies(LocalDate.now(ZONE).minusDays(56), LocalDate.now(ZONE).minusDays(1), 3.5);
        assertThat(r.anomalousDays()).extracting(a -> a.label()).containsExactly(pic.toString());
        assertThat(r.anomalousDays().get(0).direction()).isEqualTo("PIC");
    }

    @Test
    void laPrevisionIgnoreLePicEtGardeLeRythmeDeLaSemaine() {
        ForecastResponse f = ai.forecast(7, 56);
        assertThat(f.points()).hasSize(7);
        assertThat(f.method()).contains("anormale");
        f.points().forEach(p -> {
            double attendu = p.date().getDayOfWeek() == DayOfWeek.SATURDAY ? 2010 : 1010;
            assertThat(p.predictedTtc().doubleValue()).isBetween(attendu * 0.9, attendu * 1.1);
        });
    }

    @Test
    void parametresHorsLimitesDonnent400() {
        assertThatThrownBy(() -> ai.forecast(0, 60)).isInstanceOf(BusinessException.class)
                .hasMessageContaining("days");
    }
}
