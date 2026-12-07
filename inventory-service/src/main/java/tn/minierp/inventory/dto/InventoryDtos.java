package tn.minierp.inventory.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public final class InventoryDtos {
    private InventoryDtos() {
    }

    public record CategoryRequest(@Schema(example = "Informatique") @NotBlank @Size(max = 80) String name,
                                  @Schema(example = "Claviers, souris, écrans") String description) {
    }

    public record CategoryResponse(Long id, String name, String description) {
    }

    public record ProductRequest(
            @Schema(example = "KB-USB-001") @NotBlank @Size(max = 50) String sku,
            @Schema(example = "Clavier USB") @NotBlank @Size(max = 150) String name,
            @Schema(example = "Clavier AZERTY filaire") String description,
            @Schema(example = "45.500") @NotNull @DecimalMin(value = "0.0", inclusive = false) BigDecimal price,
            @Schema(example = "30.000") @DecimalMin("0.0") BigDecimal costPrice,
            @Schema(example = "50", description = "Stock initial (ensuite modifié uniquement par gRPC)") @Min(0) Integer stockQuantity,
            @Schema(example = "5") @Min(0) Integer minStockLevel,
            @Schema(example = "1") Long categoryId,
            @Schema(example = "https://exemple.tn/images/clavier.jpg", description = "Image pour la boutique en ligne")
            @Size(max = 500) String imageUrl) {
    }

    public record ProductResponse(Long id, String sku, String name, String description, BigDecimal price,
                                  BigDecimal costPrice, Integer stockQuantity, Integer minStockLevel, boolean lowStock,
                                  Long categoryId, String categoryName, String imageUrl) {
    }
}
