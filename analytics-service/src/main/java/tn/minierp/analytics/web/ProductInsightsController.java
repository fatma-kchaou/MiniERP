package tn.minierp.analytics.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;
import tn.minierp.analytics.dto.InsightDtos.RecommendResponse;
import tn.minierp.analytics.dto.InsightDtos.RestockResponse;
import tn.minierp.analytics.service.ProductInsightsService;

@RestController
@Tag(name = "IA produits", description = "Réapprovisionnement suggéré (gérants) et recommandations (boutique, public)")
public class ProductInsightsController {

    private final ProductInsightsService service;

    public ProductInsightsController(ProductInsightsService service) {
        this.service = service;
    }

    @GetMapping("/api/v1/analytics/ai/restock")
    @Operation(summary = "Produits à réapprovisionner et quantités suggérées (US-75)")
    public RestockResponse restock(@RequestParam(defaultValue = "30") int historyDays,
                                   @RequestParam(defaultValue = "14") int coverDays) {
        return service.restock(historyDays, coverDays);
    }

    @GetMapping("/api/v1/recommendations/{productId}")
    @Operation(summary = "Produits souvent achetés avec ce produit (US-76, utilisé par la boutique)")
    public RecommendResponse recommend(@PathVariable long productId, @RequestParam(defaultValue = "5") int limit) {
        return service.recommend(productId, limit);
    }
}
