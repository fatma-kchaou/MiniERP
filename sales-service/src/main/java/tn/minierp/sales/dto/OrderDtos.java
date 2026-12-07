package tn.minierp.sales.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import tn.minierp.sales.domain.FiscalStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Commandes de la boutique en ligne (rôle CUSTOMER). */
public final class OrderDtos {
    private OrderDtos() {
    }

    public record OrderLineRequest(
            @Schema(example = "1") @NotNull Long productId,
            @Schema(example = "2") @NotNull @Min(1) @Max(99) Integer quantity) {
    }

    public record OrderRequest(
            @Schema(example = "Amira Ben Salah") @NotBlank @Size(max = 120) String fullName,
            @Schema(example = "+216 20 000 000") @NotBlank @Size(max = 30) String phone,
            @Schema(example = "12 avenue Habib Bourguiba, Sfax") @NotBlank @Size(max = 255) String address,
            @NotEmpty @Size(max = 50) @Valid List<OrderLineRequest> items) {
    }

    public record OrderLine(Long productId, String productName, Integer quantity, BigDecimal unitPriceHt,
                            BigDecimal lineHt) {
    }

    /** Statuts vus par le client : CONFIRMEE ou ANNULEE. */
    public record OrderResponse(Long id, String orderNumber, Instant orderDate, String status,
                                BigDecimal totalHt, BigDecimal totalTva, BigDecimal stampDuty, BigDecimal totalTtc,
                                List<OrderLine> items, String deliveryName, String phone, String address,
                                FiscalStatus fiscalStatus, String declarationNumber) {
    }
}
