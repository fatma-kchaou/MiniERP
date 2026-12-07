package tn.minierp.analytics.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** US-75 / US-76 : suggestions de réapprovisionnement et recommandations de produits. */
public final class InsightDtos {
    private InsightDtos() {
    }

    public record RestockSuggestion(long productId, String name, int stockQuantity, int minStockLevel,
                                    BigDecimal dailyVelocity, Integer daysLeft, LocalDate stockoutDate,
                                    int suggestedQuantity) {
    }

    public record RestockResponse(int historyDays, int coverDays, List<RestockSuggestion> suggestions, String method) {
    }

    public record Recommendation(long productId, String name, long timesBoughtTogether) {
    }

    public record RecommendResponse(long productId, List<Recommendation> products) {
    }
}
