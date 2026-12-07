package tn.minierp.purchase.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import tn.minierp.purchase.domain.PurchaseStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class PurchaseDtos {
    private PurchaseDtos() {
    }

    public record SupplierRequest(
            @Schema(example = "TechDistrib SA") @NotBlank @Size(max = 120) String name,
            @Schema(example = "ventes@techdistrib.tn") @Email String email,
            @Schema(example = "+216 70 000 000") @Size(max = 30) String phone,
            @Schema(example = "Zone industrielle, Ben Arous") String address,
            @Schema(example = "7654321B/A/000") @Size(max = 30) String fiscalNumber) {
    }

    public record SupplierResponse(Long id, String name, String email, String phone, String address,
                                   String fiscalNumber) {
    }

    public record PurchaseItemRequest(
            @Schema(example = "1") @NotNull Long productId,
            @Schema(example = "Clavier USB") @Size(max = 150) String productName,
            @Schema(example = "20") @NotNull @Min(1) Integer quantity,
            @Schema(example = "30.000") @NotNull @DecimalMin(value = "0.0", inclusive = false) BigDecimal unitCost) {
    }

    public record PurchaseRequest(@Schema(example = "1") @NotNull Long supplierId,
                                  @NotEmpty @Valid List<PurchaseItemRequest> items) {
    }

    public record PurchaseItemResponse(Long productId, String productName, Integer quantity, BigDecimal unitCost,
                                       BigDecimal lineTotal) {
    }

    public record PurchaseResponse(Long id, String orderNumber, Long supplierId, String supplierName, String createdBy,
                                   Instant orderDate, Instant receivedDate, PurchaseStatus status,
                                   BigDecimal totalAmount, List<PurchaseItemResponse> items) {
    }
}
