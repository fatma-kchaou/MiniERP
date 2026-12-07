package com.app.erp.usecase.dto;

import java.math.BigDecimal;

public class VatReportDTO {

    private BigDecimal vatRate;
    private BigDecimal baseAmount;
    private BigDecimal vatAmount;
    private BigDecimal totalAmount;
    private Integer transactionCount;

    public VatReportDTO() {
    }

    public VatReportDTO(BigDecimal vatRate, BigDecimal baseAmount, BigDecimal vatAmount) {
        this.vatRate = vatRate;
        this.baseAmount = baseAmount;
        this.vatAmount = vatAmount;
        this.totalAmount = baseAmount.add(vatAmount);
    }

    // Getters and Setters
    public BigDecimal getVatRate() {
        return vatRate;
    }

    public void setVatRate(BigDecimal vatRate) {
        this.vatRate = vatRate;
    }

    public BigDecimal getBaseAmount() {
        return baseAmount;
    }

    public void setBaseAmount(BigDecimal baseAmount) {
        this.baseAmount = baseAmount;
    }

    public BigDecimal getVatAmount() {
        return vatAmount;
    }

    public void setVatAmount(BigDecimal vatAmount) {
        this.vatAmount = vatAmount;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(BigDecimal totalAmount) {
        this.totalAmount = totalAmount;
    }

    public Integer getTransactionCount() {
        return transactionCount;
    }

    public void setTransactionCount(Integer transactionCount) {
        this.transactionCount = transactionCount;
    }
}
