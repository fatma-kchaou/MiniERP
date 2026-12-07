package tn.minierp.analytics.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Réponses JSON de la partie IA d'analytics-service (montants TTC en dinars, 3 décimales). */
public final class AiDtos {

    private AiDtos() {
    }

    @Schema(description = "Un jour prévu, avec son intervalle de confiance à 95 %")
    public record ForecastPoint(LocalDate date, String dayOfWeek, BigDecimal predictedTtc,
                                BigDecimal lowerTtc, BigDecimal upperTtc) {
    }

    @Schema(description = "Prévision du chiffre d'affaires TTC des prochains jours")
    public record ForecastResponse(
            @Schema(description = "Début de l'historique utilisé") LocalDate historyFrom,
            @Schema(description = "Fin de l'historique utilisé (hier)") LocalDate historyTo,
            int horizonDays,
            String method,
            @Schema(description = "Évolution moyenne par jour (TND), hors effet du jour de la semaine") BigDecimal trendPerDayTtc,
            @Schema(description = "Qualité d'ajustement R² (0 à 1)") double r2,
            @Schema(description = "Erreur moyenne en % sur les 7 derniers jours cachés au modèle (backtest)") Double backtestErrorPercent,
            @Schema(description = "Facteur de chaque jour de la semaine (1 = jour moyen)") Map<String, Double> weeklyFactors,
            BigDecimal totalPredictedTtc,
            List<ForecastPoint> points) {
    }

    @Schema(description = "Une valeur anormale")
    public record Anomaly(
            @Schema(description = "Date (journée) ou numéro de facture (vente)") String label,
            BigDecimal valueTtc,
            @Schema(description = "Score z modifié ; |score| > seuil = anomalie") double score,
            @Schema(description = "PIC (trop haut) ou CHUTE (trop bas)") String direction) {
    }

    @Schema(description = "Résultat de la détection d'anomalies")
    public record AnomalyResponse(LocalDate from, LocalDate to, double threshold,
                                  BigDecimal medianDailyTtc, int daysAnalysed, List<Anomaly> anomalousDays,
                                  BigDecimal medianSaleTtc, int salesAnalysed, List<Anomaly> anomalousSales) {
    }

    @Schema(description = "Synthèse automatique : chiffres clés et phrases en français")
    public record InsightsResponse(LocalDate from, LocalDate to, long salesCount, BigDecimal revenueTtc,
                                   BigDecimal averagePerDayTtc,
                                   @Schema(description = "7 derniers jours comparés aux 7 précédents, en %") Double weekOverWeekPercent,
                                   String bestDay, String weakestDay,
                                   BigDecimal forecastNext7DaysTtc, int anomaliesCount,
                                   List<String> messages) {
    }

    @Schema(description = "Résultat de la création ou suppression des données de démonstration")
    public record DemoDataResponse(int days, long sales, String message) {
    }

    @Schema(description = "Analyse et conseils rédigés par l'API Google Gemini (ou par les règles si Gemini est indisponible)")
    public record AdviceResponse(
            @Schema(description = "GEMINI = texte écrit par l'API externe ; REGLES = repli local") String source,
            @Schema(description = "Modèle Gemini utilisé (null en repli)") String model,
            @Schema(description = "Analyse et conseils en français") String advice,
            @Schema(description = "Pourquoi le repli a été utilisé (null si Gemini a répondu)") String fallbackReason,
            @Schema(description = "Chiffres calculés en Java et envoyés à Gemini") InsightsResponse facts) {
    }

    @Schema(description = "Un message précédent de la conversation (pour garder le fil)")
    public record ChatTurn(@Schema(description = "user ou assistant") String role, String text) {
    }

    @Schema(description = "Question posée à l'assistant MiniERP AI")
    public record ChatRequest(@Schema(description = "La question (500 caractères max)") String question,
                              @Schema(description = "Messages précédents (les 6 derniers sont utilisés)") List<ChatTurn> history) {
    }

    @Schema(description = "Réponse de l'assistant MiniERP AI")
    public record ChatResponse(
            @Schema(description = "Réponse en français") String answer,
            @Schema(description = "GEMINI = rédigée par l'API externe ; REGLES = repli local") String source,
            String model,
            @Schema(description = "Pourquoi le repli a été utilisé (null si Gemini a répondu)") String fallbackReason,
            @Schema(description = "Données de l'ERP utilisées pour répondre") List<String> dataUsed) {
    }
}
