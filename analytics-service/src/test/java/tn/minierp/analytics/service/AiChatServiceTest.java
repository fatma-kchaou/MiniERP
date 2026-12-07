package tn.minierp.analytics.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.minierp.analytics.client.GeminiClient;
import tn.minierp.analytics.dto.AiDtos.ChatRequest;
import tn.minierp.analytics.dto.AiDtos.ChatResponse;
import tn.minierp.analytics.dto.AiDtos.ChatTurn;
import tn.minierp.analytics.dto.InsightDtos.RestockResponse;
import tn.minierp.analytics.dto.InsightDtos.RestockSuggestion;
import tn.minierp.analytics.exception.BusinessException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AiChatServiceTest {

    private final AnalyticsService analytics = mock(AnalyticsService.class);
    private final AiAnalyticsService ai = mock(AiAnalyticsService.class);
    private final ProductInsightsService products = mock(ProductInsightsService.class);
    private final GeminiClient gemini = mock(GeminiClient.class);
    private final AiChatService chat = new AiChatService(analytics, ai, products, gemini, "TND");

    @BeforeEach
    void data() {
        when(analytics.today()).thenReturn(LocalDate.of(2026, 12, 6));
        when(analytics.report(any(), any())).thenReturn(new AnalyticsService.Report(42,
                new BigDecimal("10000.000"), new BigDecimal("1900.000"), new BigDecimal("11901.000")));
        when(ai.insights(30)).thenThrow(new BusinessException(org.springframework.http.HttpStatus.UNPROCESSABLE_ENTITY, "pas d'historique"));
        when(products.restock(30, 14)).thenReturn(new RestockResponse(30, 14, List.of(new RestockSuggestion(
                7, "Souris USB", 3, 5, new BigDecimal("1.5"), 2, LocalDate.of(2026, 12, 8), 18)), "vitesse"));
    }

    @Test
    void geminiRecoitLesChiffresLaConversationEtLaQuestion() {
        when(gemini.model()).thenReturn("gemini-test");
        when(gemini.generate(eq(AiChatService.SYSTEM_INSTRUCTION), anyString())).thenReturn("Ce mois-ci : 11 901,000 TND.");

        ChatResponse r = chat.chat(new ChatRequest("Quel est mon chiffre d'affaires ?",
                List.of(new ChatTurn("user", "Bonjour"), new ChatTurn("assistant", "Bonjour !"))));

        assertThat(r.source()).isEqualTo("GEMINI");
        assertThat(r.answer()).contains("11 901");
        assertThat(r.dataUsed()).anyMatch(d -> d.startsWith("Stocks"));
        verify(gemini).generate(anyString(), argThat(p -> p.contains("11901.000") && p.contains("Souris USB")
                && p.contains("Utilisateur : Bonjour") && p.endsWith("QUESTION : Quel est mon chiffre d'affaires ?")));
    }

    @Test
    void repliParMotsClesSiGeminiIndisponible() {
        when(gemini.generate(anyString(), anyString())).thenThrow(new GeminiClient.GeminiUnavailableException("quota"));

        ChatResponse ventes = chat.chat(new ChatRequest("Quel est mon chiffre d'affaires ?", null));
        ChatResponse stock = chat.chat(new ChatRequest("Quels produits dois-je réapprovisionner ?", null));

        assertThat(ventes.source()).isEqualTo("REGLES");
        assertThat(ventes.answer()).contains("42 ventes", "11901.000");
        assertThat(stock.answer()).contains("Souris USB", "commander 18");
    }

    @Test
    void questionVideOuTropLongue() {
        assertThatThrownBy(() -> chat.chat(new ChatRequest("  ", null))).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> chat.chat(new ChatRequest("x".repeat(501), null))).hasMessageContaining("500");
        verifyNoInteractions(gemini);
    }
}
