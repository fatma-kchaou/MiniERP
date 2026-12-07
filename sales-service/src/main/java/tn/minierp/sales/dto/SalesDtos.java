package tn.minierp.sales.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import tn.minierp.sales.domain.FiscalStatus;
import tn.minierp.sales.domain.SaleChannel;
import tn.minierp.sales.domain.SaleStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class SalesDtos {
    private SalesDtos() {
    }

    public record ClientRequest(
            @Schema(example = "Société Carthage SARL") @NotBlank @Size(max = 120) String name,
            @Schema(example = "contact@carthage.tn") @Email String email,
            @Schema(example = "+216 71 000 000") @Size(max = 30) String phone,
            @Schema(example = "12 rue de Marseille, Tunis") String address,
            @Schema(example = "1234567A/M/000") @Size(max = 30) String fiscalNumber) {
    }

    public record ClientResponse(Long id, String name, String email, String phone, String address, String fiscalNumber) {
    }

    public record SaleItemRequest(
            @Schema(example = "1") @NotNull Long productId,
            @Schema(example = "Clavier USB", description = "Facultatif : repris du catalogue (gRPC GetProduct) si absent")
            @Size(max = 150) String productName,
            @Schema(example = "2") @NotNull @Min(1) Integer quantity,
            @Schema(example = "45.500", description = "Facultatif : prix du catalogue (gRPC GetProduct) si absent")
            @DecimalMin(value = "0.0", inclusive = false) BigDecimal unitPrice) {
    }

    public record SaleRequest(
            @Schema(example = "1") @NotNull Long clientId,
            @NotEmpty @Valid List<SaleItemRequest> items) {
    }

    public record SaleItemResponse(Long productId, String productName, Integer quantity, BigDecimal unitPrice,
                                   BigDecimal lineHt) {
    }

    public record SaleResponse(Long id, String invoiceNumber, Long clientId, String clientName, String cashierEmail,
                               Instant saleDate, SaleStatus status, BigDecimal totalHt, BigDecimal totalTva,
                               BigDecimal stampDuty, BigDecimal totalTtc, List<SaleItemResponse> items,
                               FiscalStatus fiscalStatus, String declarationNumber, String fiscalMessage,
                               SaleChannel channel) {
    }
}
