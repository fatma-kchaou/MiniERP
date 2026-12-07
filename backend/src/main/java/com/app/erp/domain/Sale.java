package com.app.erp.domain;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "sales")
public class Sale {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "client_id")
    @JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
    private Client client;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "user_id")
    @JsonIgnoreProperties({"hibernateLazyInitializer", "handler", "password"})
    private User user;

    private LocalDateTime saleDate;
    private BigDecimal totalAmount;
    private String status; // PENDING, PAID, CANCELLED

    // Sequential invoice number (distinct from database id) e.g. INV-2025-00001
    private String invoiceNumber;

    // Financial breakdown for Tunisian compliance
    private BigDecimal totalHt;      // Sum of line bases HT
    private BigDecimal totalTva;     // Sum of VAT amounts
    private BigDecimal totalTtc;     // HT + TVA + stamp duty - discounts
    private BigDecimal stampDuty;    // Timbre fiscal (often 1.000 TND)
    private BigDecimal discountTotal; // Total discounts applied

    // Payment terms
    private String paymentTerms; // e.g. "Paiement comptant" or "30 jours"
    private java.time.LocalDate paymentDueDate;

    @OneToMany(mappedBy = "sale", cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    @JsonIgnoreProperties("sale")
    private List<SaleItem> items;

    // Explicit getters fallback
    public Long getId() {
        return id;
    }

    public Client getClient() {
        return client;
    }

    public User getUser() {
        return user;
    }

    public LocalDateTime getSaleDate() {
        return saleDate;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public String getStatus() {
        return status;
    }

    public String getInvoiceNumber() {
        return invoiceNumber;
    }

    public BigDecimal getTotalHt() {
        return totalHt;
    }

    public BigDecimal getTotalTva() {
        return totalTva;
    }

    public BigDecimal getTotalTtc() {
        return totalTtc;
    }

    public BigDecimal getStampDuty() {
        return stampDuty;
    }

    public BigDecimal getDiscountTotal() {
        return discountTotal;
    }

    public String getPaymentTerms() {
        return paymentTerms;
    }

    public java.time.LocalDate getPaymentDueDate() {
        return paymentDueDate;
    }

    public List<SaleItem> getItems() {
        return items;
    }

    // Setters needed for service logic and controllers
    public void setId(Long id) {
        this.id = id;
    }

    public void setClient(Client client) {
        this.client = client;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public void setSaleDate(LocalDateTime saleDate) {
        this.saleDate = saleDate;
    }

    public void setTotalAmount(BigDecimal totalAmount) {
        this.totalAmount = totalAmount;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public void setInvoiceNumber(String invoiceNumber) {
        this.invoiceNumber = invoiceNumber;
    }

    public void setTotalHt(BigDecimal totalHt) {
        this.totalHt = totalHt;
    }

    public void setTotalTva(BigDecimal totalTva) {
        this.totalTva = totalTva;
    }

    public void setTotalTtc(BigDecimal totalTtc) {
        this.totalTtc = totalTtc;
    }

    public void setStampDuty(BigDecimal stampDuty) {
        this.stampDuty = stampDuty;
    }

    public void setDiscountTotal(BigDecimal discountTotal) {
        this.discountTotal = discountTotal;
    }

    public void setPaymentTerms(String paymentTerms) {
        this.paymentTerms = paymentTerms;
    }

    public void setPaymentDueDate(java.time.LocalDate paymentDueDate) {
        this.paymentDueDate = paymentDueDate;
    }

    public void setItems(List<SaleItem> items) {
        this.items = items;
    }
}
