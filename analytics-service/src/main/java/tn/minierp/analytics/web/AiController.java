package tn.minierp.analytics.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import tn.minierp.analytics.dto.AiDtos.*;
import tn.minierp.analytics.service.AiAnalyticsService;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/analytics/ai")
@Tag(name = "IA - Analyse des ventes",
        description = "Prévision du chiffre d'affaires, détection d'anomalies et synthèse automatique (ADMIN, MANAGER). "
                + "Modèles codés en Java, sans service externe : régression linéaire + saisonnalité hebdomadaire, score z robuste.")
public class AiController {

    private final AiAnalyticsService ai;

    public AiController(AiAnalyticsService ai) {
        this.ai = ai;
    }

    @GetMapping("/forecast")
    @Operation(summary = "Prévoir le chiffre d'affaires TTC des prochains jours",
            description = "Le modèle apprend la tendance et l'effet du jour de la semaine sur l'historique (jusqu'à hier), "
                    + "puis prévoit chaque jour avec un intervalle de confiance à 95 %. "
                    + "backtestErrorPercent = erreur moyenne quand on cache les 7 derniers jours au modèle.")
    @ApiResponse(responseCode = "200", description = "Prévision calculée")
    @ApiResponse(responseCode = "400", description = "Paramètre hors limites")
    @ApiResponse(responseCode = "422", description = "Pas assez d'historique (au moins 7 jours dont 3 avec des ventes)")
    public ForecastResponse forecast(
            @Parameter(description = "Nombre de jours à prévoir (1 à 30)") @RequestParam(defaultValue = "7") int days,
            @Parameter(description = "Jours d'historique utilisés (7 à 365)") @RequestParam(defaultValue = "60") int history) {
        return ai.forecast(days, history);
    }

    @GetMapping("/anomalies")
    @Operation(summary = "Détecter les journées et les ventes anormales",
            description = "Score z modifié (médiane et écart absolu médian) : une valeur dont |score| dépasse le seuil est "
                    + "une anomalie. PIC = trop haut, CHUTE = trop bas. Par défaut : les 30 derniers jours, seuil 3,5.")
    @ApiResponse(responseCode = "400", description = "Dates ou seuil invalides")
    public AnomalyResponse anomalies(
            @Parameter(description = "Début (AAAA-MM-JJ), par défaut il y a 30 jours")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @Parameter(description = "Fin (AAAA-MM-JJ), par défaut hier")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @Parameter(description = "Seuil du score (1 à 10, 3,5 conseillé)") @RequestParam(defaultValue = "3.5") double threshold) {
        return ai.anomalies(from, to, threshold);
    }

    @GetMapping("/insights")
    @Operation(summary = "Synthèse automatique en français",
            description = "Chiffres clés, évolution sur 7 jours, meilleur et pire jour de la semaine, prévision à 7 jours "
                    + "et anomalies, rédigés en phrases simples.")
    public InsightsResponse insights(
            @Parameter(description = "Jours analysés (14 à 365)") @RequestParam(defaultValue = "30") int history) {
        return ai.insights(history);
    }

    @PostMapping("/demo-data")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Créer un historique de démonstration (ADMIN)",
            description = "Génère des ventes réalistes (tendance, week-end, bruit, 1 pic et 1 chute) avec un sale_id "
                    + "négatif et des factures DEMO-… Les vraies ventes ne sont pas touchées. Relancer remplace la démo.")
    @ApiResponse(responseCode = "201", description = "Données créées")
    public DemoDataResponse seed(
            @Parameter(description = "Nombre de jours (14 à 365)") @RequestParam(defaultValue = "90") int days) {
        return ai.seedDemo(days);
    }

    @DeleteMapping("/demo-data")
    @Operation(summary = "Supprimer l'historique de démonstration (ADMIN)")
    public DemoDataResponse clear() {
        return ai.clearDemo();
    }
}
