package tn.minierp.sales.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;

import java.time.Instant;

public final class CompanyDtos {
    private CompanyDtos() {
    }

    /** Même format de matricule que le XSD de la plateforme fiscale : sinon toutes les déclarations seraient refusées. */
    public static final String FISCAL_NUMBER_PATTERN = "[0-9]{7}[A-Z]/[A-Z]/[A-Z]/[0-9]{3}|[0-9]{7}[A-Z]/[A-Z]/[0-9]{3}";

    public record CompanyRequest(
            @Schema(example = "MiniERP Cloud SARL") @NotBlank @Size(max = 150) String name,
            @Schema(example = "Route de Tunis km 4, Sfax") @Size(max = 255) String address,
            @Schema(example = "1234567A/M/A/000") @NotBlank
            @Pattern(regexp = FISCAL_NUMBER_PATTERN, message = "format attendu : 1234567A/M/A/000 ou 1234567A/M/000")
            String fiscalNumber,
            @Schema(example = "B0112342026") @Size(max = 60) String tradeRegister,
            @Schema(example = "10 000 DT") @Size(max = 60) String capital,
            @Schema(example = "+216 74 000 000") @Size(max = 30) String phone,
            @Schema(example = "contact@minierp.tn") @Email @Size(max = 150) String email) {
    }

    public record CompanyResponse(String name, String address, String fiscalNumber, String tradeRegister,
                                  String capital, String phone, String email, Instant updatedAt, String updatedBy) {
    }
}
