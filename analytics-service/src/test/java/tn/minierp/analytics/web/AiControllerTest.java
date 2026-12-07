package tn.minierp.analytics.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import tn.minierp.analytics.dto.AiDtos.ForecastPoint;
import tn.minierp.analytics.dto.AiDtos.ForecastResponse;
import tn.minierp.analytics.exception.BusinessException;
import tn.minierp.analytics.service.AiAnalyticsService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Test d'intégration de la couche REST : routes, JSON, codes HTTP et gestion centralisée des erreurs. */
@WebMvcTest(AiController.class)
class AiControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockBean
    private AiAnalyticsService ai;

    @Test
    void prevision200() throws Exception {
        LocalDate d = LocalDate.of(2026, 12, 1);
        when(ai.forecast(7, 60)).thenReturn(new ForecastResponse(d.minusDays(60), d.minusDays(1), 7, "test",
                BigDecimal.ONE, 0.9, 5.0, Map.of("lundi", 1.0), new BigDecimal("1000.000"),
                List.of(new ForecastPoint(d, "mardi", new BigDecimal("1000.000"), new BigDecimal("900.000"),
                        new BigDecimal("1100.000")))));
        mvc.perform(get("/api/v1/analytics/ai/forecast"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.horizonDays").value(7))
                .andExpect(jsonPath("$.points[0].date").value("2026-12-01"));
    }

    @Test
    void historiqueInsuffisant422() throws Exception {
        when(ai.forecast(7, 60)).thenThrow(new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "Pas assez d'historique"));
        mvc.perform(get("/api/v1/analytics/ai/forecast"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value("Pas assez d'historique"));
    }

    @Test
    void parametreMalForme400() throws Exception {
        mvc.perform(get("/api/v1/analytics/ai/forecast").param("days", "abc"))
                .andExpect(status().isBadRequest());
    }
}
