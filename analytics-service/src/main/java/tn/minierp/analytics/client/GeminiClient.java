package tn.minierp.analytics.client;

import com.fasterxml.jackson.databind.JsonNode;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.List;
import java.util.Map;

/**
 * Client REST de l'API externe Google Gemini (endpoint generateContent).
 *
 * - La clé est lue dans GEMINI_API_KEY (fichier .env) et envoyée dans l'en-tête x-goog-api-key, jamais dans l'URL ni les logs.
 * - Délai maximal GEMINI_TIMEOUT_MS (8 s par défaut, en dessous des 10 s de la gateway).
 * - Circuit breaker Resilience4j « gemini » : après plusieurs échecs, on n'appelle plus Gemini pendant 30 s
 *   et l'appelant utilise directement son repli.
 */
@Component
public class GeminiClient {

    private static final Logger log = LoggerFactory.getLogger(GeminiClient.class);

    private final RestClient http;
    private final String apiKey;
    private final String model;
    private final CircuitBreaker breaker;

    @Autowired
    public GeminiClient(RestClient.Builder builder,
                        @Value("${GEMINI_API_URL:https://generativelanguage.googleapis.com/v1beta}") String baseUrl,
                        @Value("${GEMINI_API_KEY:}") String apiKey,
                        @Value("${GEMINI_MODEL:gemini-3.5-flash-lite}") String model,
                        @Value("${GEMINI_TIMEOUT_MS:8000}") int timeoutMs,
                        CircuitBreakerRegistry breakers) {
        this(builder.baseUrl(baseUrl).requestFactory(timeouts(timeoutMs)).build(),
                apiKey, model, breakers.circuitBreaker("gemini"));
    }

    /** Constructeur utilisé par les tests (RestClient simulé). */
    GeminiClient(RestClient http, String apiKey, String model, CircuitBreaker breaker) {
        this.http = http;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = model;
        this.breaker = breaker;
    }

    private static SimpleClientHttpRequestFactory timeouts(int timeoutMs) {
        SimpleClientHttpRequestFactory f = new SimpleClientHttpRequestFactory();
        f.setConnectTimeout(Math.min(timeoutMs, 3000));
        f.setReadTimeout(timeoutMs);
        return f;
    }

    public boolean configured() {
        return !apiKey.isEmpty();
    }

    public String model() {
        return model;
    }

    /**
     * Envoie une consigne (systemInstruction) et une question à Gemini, renvoie le texte généré.
     *
     * @throws GeminiUnavailableException clé absente, délai dépassé, erreur HTTP, réponse vide ou circuit ouvert
     */
    public String generate(String systemInstruction, String prompt) {
        if (!configured()) {
            throw new GeminiUnavailableException("clé GEMINI_API_KEY absente dans .env");
        }
        try {
            return breaker.executeSupplier(() -> call(systemInstruction, prompt));
        } catch (CallNotPermittedException e) {
            throw new GeminiUnavailableException("circuit ouvert : Gemini a échoué plusieurs fois, nouvel essai dans 30 s");
        } catch (RestClientResponseException e) {
            log.warn("Gemini a répondu HTTP {}", e.getStatusCode().value());
            throw new GeminiUnavailableException("Gemini a répondu HTTP " + e.getStatusCode().value()
                    + (e.getStatusCode().value() == 429 ? " (quota gratuit dépassé)" : ""));
        } catch (ResourceAccessException e) {
            log.warn("Gemini injoignable : {}", e.getMessage());
            throw new GeminiUnavailableException("Gemini injoignable ou trop lent");
        } catch (RestClientException e) {
            throw new GeminiUnavailableException("réponse Gemini illisible");
        }
    }

    private String call(String systemInstruction, String prompt) {
        Map<String, Object> body = Map.of(
                "systemInstruction", Map.of("parts", List.of(Map.of("text", systemInstruction))),
                "contents", List.of(Map.of("role", "user", "parts", List.of(Map.of("text", prompt)))));
        JsonNode response = http.post()
                .uri("/models/{model}:generateContent", model)
                .header("x-goog-api-key", apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(JsonNode.class);
        return extractText(response);
    }

    /** Texte = concaténation des parts du 1er candidat (sauf les parts de « réflexion », thought = true). */
    static String extractText(JsonNode response) {
        StringBuilder text = new StringBuilder();
        if (response != null) {
            for (JsonNode part : response.path("candidates").path(0).path("content").path("parts")) {
                if (!part.path("thought").asBoolean(false) && part.hasNonNull("text")) {
                    text.append(part.get("text").asText());
                }
            }
        }
        if (text.toString().isBlank()) {
            String reason = response == null ? "vide" : response.path("candidates").path(0).path("finishReason").asText("vide");
            throw new GeminiUnavailableException("Gemini n'a renvoyé aucun texte (" + reason + ")");
        }
        return text.toString().trim();
    }

    /** Gemini ne peut pas répondre : l'appelant utilise son repli. */
    public static class GeminiUnavailableException extends RuntimeException {
        public GeminiUnavailableException(String message) {
            super(message);
        }
    }
}
