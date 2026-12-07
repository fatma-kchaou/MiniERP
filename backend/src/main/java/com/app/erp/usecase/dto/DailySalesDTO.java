package com.app.erp.usecase.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public class DailySalesDTO {

    private LocalDate date;
    private BigDecimal revenue;
    private BigDecimal profit;
    private Integer salesCount;

    public DailySalesDTO() {
    }

    public DailySalesDTO(LocalDate date, BigDecimal revenue, Integer salesCount) {
        this.date = date;
        this.revenue = revenue;
        this.salesCount = salesCount;
    }

    // Getters and Setters
    public LocalDate getDate() {
        return date;
    }

    public void setDate(LocalDate date) {
        this.date = date;
    }

    public BigDecimal getRevenue() {
        return revenue;
    }

    public void setRevenue(BigDecimal revenue) {
        this.revenue = revenue;
    }

    public BigDecimal getProfit() {
        return profit;
    }

    public void setProfit(BigDecimal profit) {
        this.profit = profit;
    }

    public Integer getSalesCount() {
        return salesCount;
    }

    public void setSalesCount(Integer salesCount) {
        this.salesCount = salesCount;
    }
}
