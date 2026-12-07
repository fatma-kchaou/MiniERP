package tn.minierp.analytics.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;
import tn.minierp.analytics.dto.AiDtos.AdviceResponse;
import tn.minierp.analytics.dto.AiDtos.ChatRequest;
import tn.minierp.analytics.dto.AiDtos.ChatResponse;
import tn.minierp.analytics.service.AiAdvisorService;
import tn.minierp.analytics.service.AiChatService;

@RestController
@RequestMapping("/api/v1/analytics/ai")
@Tag(name = "IA - Conseils (API Gemini)",
        description = "analytics-service consomme l'API externe Google Gemini pour rédiger une analyse et des conseils "
                + "à partir des chiffres calculés en Java. Repli automatique sur des règles si Gemini est indisponible.")
public class AiAdviceController {

    private final AiAdvisorService advisor;
    private final AiChatService chat;

    public AiAdviceController(AiAdvisorService advisor, AiChatService chat) {
        this.advisor = advisor;
        this.chat = chat;
    }

    @GetMapping("/advice")
    @Operation(summary = "Analyse et conseils rédigés par Gemini (ADMIN, MANAGER)",
            description = "1) calcule les chiffres clés (synthèse, prévision, anomalies) ; 2) les envoie à l'API Gemini ; "
                    + "3) renvoie le texte. source = GEMINI ou REGLES (repli : clé absente, quota, panne, circuit ouvert).")
    @ApiResponse(responseCode = "200", description = "Conseils renvoyés (par Gemini ou par le repli)")
    @ApiResponse(responseCode = "400", description = "history hors limites (14 à 365)")
    public AdviceResponse advice(
            @Parameter(description = "Jours analysés (14 à 365)") @RequestParam(defaultValue = "30") int history) {
        return advisor.advice(history);
    }

    @PostMapping("/chat")
    @Operation(summary = "Assistant MiniERP AI : poser une question (ADMIN, MANAGER)",
            description = "Java rassemble les chiffres de l'ERP (ventes, synthèse, stocks à réapprovisionner), puis Gemini "
                    + "répond à la question. source = GEMINI ou REGLES (repli par mots-clés si Gemini est indisponible).")
    @ApiResponse(responseCode = "200", description = "Réponse de l'assistant")
    @ApiResponse(responseCode = "400", description = "Question vide ou trop longue (500 caractères max)")
    public ChatResponse chat(@RequestBody ChatRequest request) {
        return chat.chat(request);
    }
}
