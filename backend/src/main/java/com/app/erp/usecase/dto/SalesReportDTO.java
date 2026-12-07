package com.app.erp.usecase.dto;

import java.math.BigDecimal;
import java.util.List;

public class SalesReportDTO {

    private BigDecimal totalRevenue;
    private BigDecimal totalHt;
    private BigDecimal totalTva;
    private BigDecimal totalProfit;
    private Integer totalSales;
    private Integer totalItems;
    private BigDecimal averageOrderValue;
    private List<ProductSalesDTO> topProducts;
    private List<VatReportDTO> vatBreakdown;
    private List<DailySalesDTO> dailySales;

    public SalesReportDTO() {
    }

    // Getters and Setters
    public BigDecimal getTotalRevenue() {
        return totalRevenue;
    }

    public void setTotalRevenue(BigDecimal totalRevenue) {
        this.totalRevenue = totalRevenue;
    }

    public BigDecimal getTotalHt() {
        return totalHt;
    }

    public void setTotalHt(BigDecimal totalHt) {
        this.totalHt = totalHt;
    }

    public BigDecimal getTotalTva() {
        return totalTva;
    }

    public void setTotalTva(BigDecimal totalTva) {
        this.totalTva = totalTva;
    }

    public BigDecimal getTotalProfit() {
        return totalProfit;
    }

    public void setTotalProfit(BigDecimal totalProfit) {
        this.totalProfit = totalProfit;
    }

    public Integer getTotalSales() {
        return totalSales;
    }

    public void setTotalSales(Integer totalSales) {
        this.totalSales = totalSales;
    }

    public Integer getTotalItems() {
        return totalItems;
    }

    public void setTotalItems(Integer totalItems) {
        this.totalItems = totalItems;
    }

    public BigDecimal getAverageOrderValue() {
        return averageOrderValue;
    }

    public void setAverageOrderValue(BigDecimal averageOrderValue) {
        this.averageOrderValue = averageOrderValue;
    }

    public List<ProductSalesDTO> getTopProducts() {
        return topProducts;
    }

    public void setTopProducts(List<ProductSalesDTO> topProducts) {
        this.topProducts = topProducts;
    }

    public List<VatReportDTO> getVatBreakdown() {
        return vatBreakdown;
    }

    public void setVatBreakdown(List<VatReportDTO> vatBreakdown) {
        this.vatBreakdown = vatBreakdown;
    }

    public List<DailySalesDTO> getDailySales() {
        return dailySales;
    }

    public void setDailySales(List<DailySalesDTO> dailySales) {
        this.dailySales = dailySales;
    }
}
