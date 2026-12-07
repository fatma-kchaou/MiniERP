package tn.minierp.analytics.client;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/** L'API Gemini est simulée (MockRestServiceServer) : aucun appel réel, aucune clé nécessaire. */
class GeminiClientTest {

    private static final String URL = "http://gemini.test/models/gemini-test:generateContent";

    private RestClient.Builder builder;
    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        builder = RestClient.builder().baseUrl("http://gemini.test");
        server = MockRestServiceServer.bindTo(builder).build();
    }

    private GeminiClient client(String key, CircuitBreaker breaker) {
        return new GeminiClient(builder.build(), key, "gemini-test", breaker);
    }

    @Test
    void envoieLaCleEnEnteteEtRenvoieLeTexteSansLaReflexion() {
        server.expect(requestTo(URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", "cle-test"))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value("Question"))
                .andExpect(jsonPath("$.systemInstruction.parts[0].text").value("Consigne"))
                .andRespond(withSuccess("""
                        {"candidates":[{"content":{"parts":[
                          {"text":"je réfléchis","thought":true},
                          {"text":"Analyse : les ventes montent."}]},"finishReason":"STOP"}]}""",
                        MediaType.APPLICATION_JSON));

        String text = client("cle-test", CircuitBreaker.ofDefaults("t")).generate("Consigne", "Question");

        assertThat(text).isEqualTo("Analyse : les ventes montent.");
        server.verify();
    }

    @Test
    void quotaDepasse429() {
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

        assertThatThrownBy(() -> client("cle-test", CircuitBreaker.ofDefaults("t")).generate("c", "q"))
                .isInstanceOf(GeminiClient.GeminiUnavailableException.class)
                .hasMessageContaining("429");
    }

    @Test
    void sansCleAucunAppel() {
        GeminiClient c = client("", CircuitBreaker.ofDefaults("t"));

        assertThat(c.configured()).isFalse();
        assertThatThrownBy(() -> c.generate("c", "q")).hasMessageContaining("GEMINI_API_KEY");
        server.verify();                                     // aucune requête attendue, aucune envoyée
    }

    @Test
    void reponseSansTexte() {
        server.expect(requestTo(URL)).andRespond(withSuccess(
                "{\"candidates\":[{\"finishReason\":\"SAFETY\"}]}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client("cle-test", CircuitBreaker.ofDefaults("t")).generate("c", "q"))
                .hasMessageContaining("SAFETY");
    }

    @Test
    void circuitOuvertApresDeuxPannes() {
        CircuitBreaker breaker = CircuitBreaker.of("t", CircuitBreakerConfig.custom()
                .slidingWindowSize(2).minimumNumberOfCalls(2).failureRateThreshold(50).build());
        server.expect(ExpectedCount.times(2), requestTo(URL)).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        GeminiClient c = client("cle-test", breaker);

        assertThatThrownBy(() -> c.generate("c", "q")).hasMessageContaining("503");
        assertThatThrownBy(() -> c.generate("c", "q")).hasMessageContaining("503");
        assertThatThrownBy(() -> c.generate("c", "q")).hasMessageContaining("circuit ouvert");  // 3e appel : pas de HTTP
        server.verify();
    }
}
