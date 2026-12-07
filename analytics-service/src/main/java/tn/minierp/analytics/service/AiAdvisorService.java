package tn.minierp.analytics.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tn.minierp.analytics.client.GeminiClient;
import tn.minierp.analytics.dto.AiDtos.AdviceResponse;
import tn.minierp.analytics.dto.AiDtos.InsightsResponse;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Conseiller IA : les chiffres sont calculés en Java (AiAnalyticsService : prévision, anomalies),
 * puis l'API externe Gemini les transforme en analyse et en conseils rédigés.
 *
 * On n'envoie à Google que des chiffres agrégés (totaux, moyennes, jours), jamais de client ni de facture.
 * Si Gemini ne répond pas (clé absente, quota, panne, circuit ouvert), on renvoie des conseils
 * calculés par des règles simples : la route marche toujours (dégradation gracieuse).
 */
@Service
public class AiAdvisorService {

    private static final Logger log = LoggerFactory.getLogger(AiAdvisorService.class);

    static final String SYSTEM_INSTRUCTION = """
            Tu es un conseiller commercial pour un petit commerce tunisien qui utilise un ERP.
            Réponds en français simple, sans markdown (pas de **, pas de #).
            Utilise UNIQUEMENT les chiffres fournis : n'invente aucun chiffre, aucun produit, aucun événement.
            Les montants sont en dinars tunisiens (TND), TTC.""";

    private final AiAnalyticsService ai;
    private final GeminiClient gemini;
    private final String currency;

    public AiAdvisorService(AiAnalyticsService ai, GeminiClient gemini,
                            @Value("${COMPANY_CURRENCY:TND}") String currency) {
        this.ai = ai;
        this.gemini = gemini;
        this.currency = currency;
    }

    public AdviceResponse advice(int historyDays) {
        InsightsResponse facts = ai.insights(historyDays);      // 400 si historyDays invalide
        try {
            String text = gemini.generate(SYSTEM_INSTRUCTION, prompt(facts));
            return new AdviceResponse("GEMINI", gemini.model(), text, null, facts);
        } catch (GeminiClient.GeminiUnavailableException e) {
            log.warn("Conseils IA : repli sur les règles ({})", e.getMessage());
            return new AdviceResponse("REGLES", null, fallback(facts), e.getMessage(), facts);
        }
    }

    /** Question envoyée à Gemini : les chiffres clés + la consigne de format. */
    String prompt(InsightsResponse f) {
        StringBuilder p = new StringBuilder();
        p.append("Données de ventes du ").append(f.from()).append(" au ").append(f.to()).append(" (devise : ")
                .append(currency).append(") :\n");
        p.append("- nombre de ventes : ").append(f.salesCount()).append('\n');
        p.append("- chiffre d'affaires TTC : ").append(f.revenueTtc()).append('\n');
        p.append("- moyenne par jour : ").append(f.averagePerDayTtc()).append('\n');
        if (f.weekOverWeekPercent() != null) {
            p.append("- évolution des 7 derniers jours par rapport aux 7 précédents : ")
                    .append(f.weekOverWeekPercent()).append(" %\n");
        }
        if (f.bestDay() != null) {
            p.append("- meilleur jour de la semaine : ").append(f.bestDay())
                    .append(" ; jour le plus faible : ").append(f.weakestDay()).append('\n');
        }
        if (f.forecastNext7DaysTtc() != null) {
            p.append("- prévision des 7 prochains jours (modèle statistique) : ").append(f.forecastNext7DaysTtc()).append('\n');
        }
        p.append("- journées anormales détectées : ").append(f.anomaliesCount()).append('\n');
        p.append("Détails calculés :\n");
        f.messages().forEach(m -> p.append("  * ").append(m).append('\n'));
        p.append("""

                Rédige :
                1) « Analyse : » en 3 phrases maximum ;
                2) « Conseils : » 3 conseils concrets et numérotés (stock, personnel, promotions, vérifications) ;
                Au total 150 mots maximum.""");
        return p.toString();
    }

    /** Repli sans API externe : la synthèse calculée + des conseils par règles simples. */
    String fallback(InsightsResponse f) {
        List<String> tips = new ArrayList<>();
        if (f.weekOverWeekPercent() != null && f.weekOverWeekPercent() < -5) {
            tips.add(String.format(Locale.FRENCH, "Les ventes baissent de %.1f %% : lancer une promotion ciblée.",
                    Math.abs(f.weekOverWeekPercent())));
        } else if (f.weekOverWeekPercent() != null && f.weekOverWeekPercent() > 5) {
            tips.add("Les ventes augmentent : vérifier que le stock suivra la hausse.");
        }
        if (f.bestDay() != null) {
            tips.add("Prévoir plus de stock et de personnel le " + f.bestDay() + ".");
            tips.add("Le " + f.weakestDay() + " est le jour le plus faible : bon moment pour une offre ou l'inventaire.");
        }
        if (f.anomaliesCount() > 0) {
            tips.add("Vérifier les " + f.anomaliesCount() + " journée(s) anormale(s) : promotion, erreur de saisie ou fermeture ?");
        }
        if (tips.isEmpty()) {
            tips.add("Activité stable : continuer à suivre les ventes chaque semaine.");
        }
        StringBuilder sb = new StringBuilder("Analyse : ").append(String.join(" ", f.messages())).append("\nConseils :");
        for (int i = 0; i < tips.size(); i++) {
            sb.append('\n').append(i + 1).append(". ").append(tips.get(i));
        }
        return sb.toString();
    }
}
