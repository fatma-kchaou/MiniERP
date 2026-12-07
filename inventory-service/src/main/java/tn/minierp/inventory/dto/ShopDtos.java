package tn.minierp.inventory.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Données exposées à la boutique en ligne (US-62). Le stock exact n'est jamais renvoyé :
 * seulement « disponible » et « dernières pièces ».
 */
public final class ShopDtos {
    private ShopDtos() {
    }

    public record ShopProduct(Long id, String name, String description, BigDecimal priceHt, BigDecimal priceTtc,
                              Long categoryId, String categoryName, String imageUrl,
                              boolean available, boolean fewLeft) {
    }

    public record ShopCategory(Long id, String name, String description, long productCount) {
    }

    public record ShopPage(List<ShopProduct> items, int page, int size, long totalItems, int totalPages) {
    }
}
