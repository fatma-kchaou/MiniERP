package com.app.erp.domain;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "sale_items")
public class SaleItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sale_id")
    @JsonIgnoreProperties({"items", "hibernateLazyInitializer", "handler"})
    private Sale sale;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "product_id")
    @JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
    private Product product;

    private Integer quantity;
    private BigDecimal unitPrice;
    private BigDecimal subTotal;

    // Discount fields
    private BigDecimal discountPercent; // e.g., 0.10 for 10% discount
    private BigDecimal discountAmount;  // calculated discount amount

    // Base HT (hors taxe) for the line. For now equals subTotal (price * qty) because price is HT.
    private BigDecimal baseHt;
    // VAT rate applied to this line (e.g. 0.19 for 19%)
    private BigDecimal vatRate;
    // VAT amount for the line = baseHt * vatRate
    private BigDecimal vatAmount;
    // Total TTC for the line = baseHt + vatAmount
    private BigDecimal totalTtc;

    // Explicit getters fallback
    public Long getId() { return id; }
    public Sale getSale() { return sale; }
    public Product getProduct() { return product; }
    public Integer getQuantity() { return quantity; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public BigDecimal getSubTotal() { return subTotal; }
    public BigDecimal getDiscountPercent() { return discountPercent; }
    public BigDecimal getDiscountAmount() { return discountAmount; }
    public BigDecimal getBaseHt() { return baseHt; }
    public BigDecimal getVatRate() { return vatRate; }
    public BigDecimal getVatAmount() { return vatAmount; }
    public BigDecimal getTotalTtc() { return totalTtc; }

    // Setters needed for service logic
    public void setSale(Sale sale) { this.sale = sale; }
    public void setProduct(Product product) { this.product = product; }
    public void setQuantity(Integer quantity) { this.quantity = quantity; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
    public void setSubTotal(BigDecimal subTotal) { this.subTotal = subTotal; }
    public void setDiscountPercent(BigDecimal discountPercent) { this.discountPercent = discountPercent; }
    public void setDiscountAmount(BigDecimal discountAmount) { this.discountAmount = discountAmount; }
    public void setBaseHt(BigDecimal baseHt) { this.baseHt = baseHt; }
    public void setVatRate(BigDecimal vatRate) { this.vatRate = vatRate; }
    public void setVatAmount(BigDecimal vatAmount) { this.vatAmount = vatAmount; }
    public void setTotalTtc(BigDecimal totalTtc) { this.totalTtc = totalTtc; }
}
