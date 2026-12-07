package com.app.erp.usecase.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class CreatePaymentRequest {

    private Long saleId;      // optional
    private Long purchaseId;  // optional

    @NotNull
    @DecimalMin(value = "0.0", inclusive = false)
    private BigDecimal amount;

    @NotNull
    private String method; // CASH, CARD, CHECK, BANK_TRANSFER

    private LocalDate dueDate; // optional for credit terms
    private String referenceNumber; // optional
    private String notes; // optional
}
