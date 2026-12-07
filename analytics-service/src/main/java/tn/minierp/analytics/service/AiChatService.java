package tn.minierp.analytics.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import tn.minierp.analytics.client.GeminiClient;
import tn.minierp.analytics.dto.AiDtos.ChatRequest;
import tn.minierp.analytics.dto.AiDtos.ChatResponse;
import tn.minierp.analytics.dto.AiDtos.ChatTurn;
import tn.minierp.analytics.dto.AiDtos.InsightsResponse;
import tn.minierp.analytics.dto.InsightDtos.RestockResponse;
import tn.minierp.analytics.dto.InsightDtos.RestockSuggestion;
import tn.minierp.analytics.exception.BusinessException;

import java.text.Normalizer;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Assistant « MiniERP AI » (panneau de discussion du front).
 *
 * 1. Java rassemble les VRAIS chiffres de l'ERP : chiffre d'affaires (jour, 7 jours, mois), synthèse IA
 *    (tendance, prévision, anomalies) et produits à réapprovisionner (stock lu par gRPC dans inventory-service).
 * 2. Ces chiffres + la question sont envoyés à l'API externe Gemini, qui répond en français.
 * 3. Si Gemini est indisponible, une réponse par mots-clés est construite avec les mêmes chiffres (repli).
 *
 * Seuls des chiffres agrégés et des noms de produits sont envoyés : aucun client, aucune facture.
 */
@Service
public class AiChatService {

    private static final Logger log = LoggerFactory.getLogger(AiChatService.class);
    static final int MAX_QUESTION = 500;
    static final int MAX_HISTORY = 6;

    static final String SYSTEM_INSTRUCTION = """
            Tu es « MiniERP AI », l'assistant d'un ERP pour un petit commerce tunisien.
            Réponds en français simple, en 120 mots maximum, sans markdown (pas de **, pas de #).
            Utilise UNIQUEMENT les données de l'ERP fournies : n'invente aucun chiffre, produit ni événement.
            Si la réponse n'est pas dans les données, dis-le clairement et indique la page de l'ERP où regarder
            (Ventes, Produits, Achats, Statistiques, IA).
            Les montants sont en dinars tunisiens (TND) TTC, avec 3 décimales.""";

    private final AnalyticsService analytics;
    private final AiAnalyticsService ai;
    private final ProductInsightsService products;
    private final GeminiClient gemini;
    private final String currency;

    public AiChatService(AnalyticsService analytics, AiAnalyticsService ai, ProductInsightsService products,
                         GeminiClient gemini, @Value("${COMPANY_CURRENCY:TND}") String currency) {
        this.analytics = analytics;
        this.ai = ai;
        this.products = products;
        this.gemini = gemini;
        this.currency = currency;
    }

    public ChatResponse chat(ChatRequest request) {
        String question = request == null || request.question() == null ? "" : request.question().trim();
        if (question.isEmpty()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "La question est vide");
        }
        if (question.length() > MAX_QUESTION) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "La question dépasse " + MAX_QUESTION + " caractères");
        }
        Context ctx = context();
        try {
            String answer = gemini.generate(SYSTEM_INSTRUCTION, prompt(ctx, request.history(), question));
            return new ChatResponse(answer, "GEMINI", gemini.model(), null, ctx.used());
        } catch (GeminiClient.GeminiUnavailableException e) {
            log.warn("Assistant IA : repli sur les règles ({})", e.getMessage());
            return new ChatResponse(fallback(ctx, question), "REGLES", null, e.getMessage(), ctx.used());
        }
    }

    // ============================== Données de l'ERP ==============================

    record Context(AnalyticsService.Report today, AnalyticsService.Report week, AnalyticsService.Report month,
                   InsightsResponse insights, RestockResponse restock, List<String> used, String text) {
    }

    Context context() {
        LocalDate today = analytics.today();
        List<String> used = new ArrayList<>();
        StringBuilder t = new StringBuilder("Date du jour : ").append(today).append(" (devise : ").append(currency).append(")\n");

        AnalyticsService.Report day = analytics.report(today, today);
        AnalyticsService.Report week = analytics.report(today.minusDays(6), today);
        AnalyticsService.Report month = analytics.report(today.withDayOfMonth(1), today);
        t.append(line("Aujourd'hui", day)).append(line("7 derniers jours", week))
                .append(line("Mois en cours (depuis le " + today.withDayOfMonth(1) + ")", month));
        used.add("Chiffre d'affaires (jour, 7 jours, mois)");

        InsightsResponse insights = null;
        try {
            insights = ai.insights(30);
            t.append("Synthèse des 30 derniers jours (jusqu'à hier) :\n");
            insights.messages().forEach(m -> t.append("  - ").append(m).append('\n'));
            used.add("Synthèse IA : tendance, prévision, anomalies");
        } catch (RuntimeException e) {
            t.append("Synthèse indisponible : ").append(e.getMessage()).append('\n');
        }

        RestockResponse restock = null;
        try {
            restock = products.restock(30, 14);
            if (restock.suggestions().isEmpty()) {
                t.append("Réapprovisionnement : aucun produit à commander pour les 14 prochains jours.\n");
            } else {
                t.append("Produits à réapprovisionner (stock actuel / seuil minimal / jours restants / quantité conseillée) :\n");
                restock.suggestions().stream().limit(10).forEach(s -> t.append("  - ").append(s.name()).append(" : ")
                        .append(s.stockQuantity()).append(" / ").append(s.minStockLevel()).append(" / ")
                        .append(s.daysLeft() == null ? "?" : s.daysLeft()).append(" j / commander ")
                        .append(s.suggestedQuantity()).append('\n'));
            }
            used.add("Stocks et réapprovisionnement (inventory-service par gRPC)");
        } catch (RuntimeException e) {
            t.append("Stocks indisponibles : ").append(e.getMessage()).append('\n');
        }
        return new Context(day, week, month, insights, restock, used, t.toString());
    }

    private static String line(String label, AnalyticsService.Report r) {
        return String.format(Locale.ROOT, "%s : %d ventes, %s TND TTC (HT %s, TVA %s)%n",
                label, r.salesCount(), r.revenueTtc(), r.revenueHt(), r.vatCollected());
    }

    String prompt(Context ctx, List<ChatTurn> history, String question) {
        StringBuilder p = new StringBuilder("DONNÉES DE L'ERP :\n").append(ctx.text());
        if (history != null && !history.isEmpty()) {
            p.append("\nDÉBUT DE LA CONVERSATION :\n");
            history.stream().skip(Math.max(0, history.size() - MAX_HISTORY))
                    .filter(h -> h != null && h.text() != null && !h.text().isBlank())
                    .forEach(h -> p.append("assistant".equals(h.role()) ? "Assistant : " : "Utilisateur : ")
                            .append(h.text().length() > 600 ? h.text().substring(0, 600) : h.text()).append('\n'));
        }
        p.append("\nQUESTION : ").append(question);
        return p.toString();
    }

    // ============================== Repli sans Gemini ==============================

    /** Réponse par mots-clés, avec les mêmes chiffres, quand Gemini ne répond pas. */
    String fallback(Context ctx, String question) {
        String q = Normalizer.normalize(question.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        List<String> parts = new ArrayList<>();
        if (q.matches(".*(chiffre|vente|ca\\b|revenu|gagn).*")) {
            parts.add(String.format(Locale.FRENCH, "Ce mois-ci : %d ventes, %s TND TTC. Sur les 7 derniers jours : %s TND TTC. "
                            + "Aujourd'hui : %s TND TTC.", ctx.month().salesCount(), ctx.month().revenueTtc(),
                    ctx.week().revenueTtc(), ctx.today().revenueTtc()));
        }
        if (q.matches(".*(stock|rupture|seuil|reappro|achat|commande|acheter).*")) {
            if (ctx.restock() == null) {
                parts.add("Les stocks sont indisponibles pour le moment (inventory-service ne répond pas).");
            } else if (ctx.restock().suggestions().isEmpty()) {
                parts.add("Aucun produit à réapprovisionner pour les 14 prochains jours.");
            } else {
                StringBuilder sb = new StringBuilder("Produits à réapprovisionner : ");
                for (RestockSuggestion s : ctx.restock().suggestions().stream().limit(5).toList()) {
                    sb.append(s.name()).append(" (stock ").append(s.stockQuantity()).append(", commander ")
                            .append(s.suggestedQuantity()).append(") ; ");
                }
                parts.add(sb.substring(0, sb.length() - 3) + ".");
            }
        }
        if (parts.isEmpty() || q.matches(".*(resum|activite|semaine|bilan|situation|tendance|prevision).*")) {
            if (ctx.insights() != null) {
                parts.add(String.join(" ", ctx.insights().messages()));
            } else {
                parts.add(String.format(Locale.FRENCH, "Ce mois-ci : %d ventes, %s TND TTC.",
                        ctx.month().salesCount(), ctx.month().revenueTtc()));
            }
        }
        return String.join("\n", parts) + "\n(Réponse automatique : l'assistant Gemini est indisponible.)";
    }
}
