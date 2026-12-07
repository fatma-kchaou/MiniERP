package tn.minierp.analytics.service;

import org.junit.jupiter.api.Test;
import tn.minierp.analytics.client.GeminiClient;
import tn.minierp.analytics.dto.AiDtos.AdviceResponse;
import tn.minierp.analytics.dto.AiDtos.InsightsResponse;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class AiAdvisorServiceTest {

    private final AiAnalyticsService ai = mock(AiAnalyticsService.class);
    private final GeminiClient gemini = mock(GeminiClient.class);
    private final AiAdvisorService advisor = new AiAdvisorService(ai, gemini, "TND");

    private static InsightsResponse facts() {
        return new InsightsResponse(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), 120,
                new BigDecimal("54321.500"), new BigDecimal("1810.717"), -8.4, "samedi", "dimanche",
                new BigDecimal("12000.000"), 1, List.of("Sur les 30 derniers jours : 120 ventes."));
    }

    @Test
    void geminiRedigeLesConseilsAPartirDesVraisChiffres() {
        when(ai.insights(30)).thenReturn(facts());
        when(gemini.model()).thenReturn("gemini-test");
        when(gemini.generate(eq(AiAdvisorService.SYSTEM_INSTRUCTION), anyString())).thenReturn("Analyse : ...");

        AdviceResponse r = advisor.advice(30);

        assertThat(r.source()).isEqualTo("GEMINI");
        assertThat(r.model()).isEqualTo("gemini-test");
        assertThat(r.advice()).isEqualTo("Analyse : ...");
        assertThat(r.fallbackReason()).isNull();
        verify(gemini).generate(eq(AiAdvisorService.SYSTEM_INSTRUCTION),
                argThat(p -> p.contains("54321.500") && p.contains("samedi") && p.contains("-8.4 %")));
    }

    @Test
    void repliSurLesReglesSiGeminiIndisponible() {
        when(ai.insights(30)).thenReturn(facts());
        when(gemini.generate(anyString(), anyString()))
                .thenThrow(new GeminiClient.GeminiUnavailableException("Gemini a répondu HTTP 429"));

        AdviceResponse r = advisor.advice(30);

        assertThat(r.source()).isEqualTo("REGLES");
        assertThat(r.fallbackReason()).contains("429");
        assertThat(r.advice()).contains("Conseils :", "baissent de 8,4 %", "le samedi", "1 journée(s) anormale(s)");
    }
}
