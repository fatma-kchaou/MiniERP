package tn.minierp.analytics.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.minierp.analytics.client.InventoryLookup;
import tn.minierp.analytics.dto.InsightDtos.*;
import tn.minierp.analytics.exception.BusinessException;
import tn.minierp.analytics.repository.SaleLineRepository;
import tn.minierp.inventory.grpc.v1.ProductResponse;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * US-75 : quantité à réapprovisionner = ventes prévues sur la période à couvrir + stock de sécurité − stock actuel.
 *   vitesse = quantité vendue sur l'historique / nombre de jours ; jours restants = stock / vitesse.
 * US-76 : « souvent achetés ensemble » = produits présents dans les mêmes ventes (support de la règle A → B).
 */
@Service
@Transactional(readOnly = true)
public class ProductInsightsService {

    private final SaleLineRepository lines;
    private final InventoryLookup inventory;
    private final AnalyticsService analytics;

    public ProductInsightsService(SaleLineRepository lines, InventoryLookup inventory, AnalyticsService analytics) {
        this.lines = lines;
        this.inventory = inventory;
        this.analytics = analytics;
    }

    public RestockResponse restock(int historyDays, int coverDays) {
        int history = historyDays == 0 ? 30 : historyDays;
        int cover = coverDays == 0 ? 14 : coverDays;
        if (history < 7 || history > 365 || cover < 1 || cover > 90) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "historyDays doit être entre 7 et 365, coverDays entre 1 et 90");
        }
        LocalDate today = analytics.today();
        var since = today.minusDays(history).atStartOfDay(java.time.ZoneId.of("UTC")).toInstant();
        List<RestockSuggestion> out = new ArrayList<>();
        for (Object[] row : lines.quantitiesSince(since)) {
            long productId = ((Number) row[0]).longValue();
            long sold = ((Number) row[2]).longValue();
            ProductResponse p = inventory.product(productId).orElse(null);
            if (p == null) {
                continue;                                    // produit supprimé du catalogue
            }
            BigDecimal velocity = BigDecimal.valueOf(sold).divide(BigDecimal.valueOf(history), 3, RoundingMode.HALF_UP);
            int stock = p.getStockQuantity();
            Integer daysLeft = velocity.signum() == 0 ? null
                    : BigDecimal.valueOf(stock).divide(velocity, 0, RoundingMode.FLOOR).intValue();
            int need = velocity.multiply(BigDecimal.valueOf(cover)).setScale(0, RoundingMode.CEILING).intValue()
                    + p.getMinStockLevel() - stock;
            if (need <= 0) {
                continue;                                    // stock suffisant pour la période
            }
            out.add(new RestockSuggestion(productId, p.getName(), stock, p.getMinStockLevel(), velocity, daysLeft,
                    daysLeft == null ? null : today.plusDays(daysLeft), need));
        }
        out.sort(Comparator.comparing((RestockSuggestion s) -> s.daysLeft() == null ? Integer.MAX_VALUE : s.daysLeft())
                .thenComparing(RestockSuggestion::suggestedQuantity, Comparator.reverseOrder()));
        return new RestockResponse(history, cover, out,
                "Vitesse de vente moyenne sur " + history + " j × " + cover + " j à couvrir + seuil d'alerte − stock actuel");
    }

    public RecommendResponse recommend(long productId, int limit) {
        int n = limit <= 0 ? 5 : Math.min(limit, 20);
        List<Recommendation> recs = lines.boughtTogether(productId).stream().limit(n)
                .map(r -> new Recommendation(((Number) r[0]).longValue(), (String) r[1], ((Number) r[2]).longValue()))
                .toList();
        return new RecommendResponse(productId, recs);
    }
}
