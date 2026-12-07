package com.app.erp.usecase.service;

import com.app.erp.adapter.repository.PaymentRepository;
import com.app.erp.adapter.repository.PurchaseRepository;
import com.app.erp.adapter.repository.SaleRepository;
import com.app.erp.domain.*;
import com.app.erp.usecase.dto.CreatePaymentRequest;
import com.app.erp.usecase.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final SaleRepository saleRepository;
    private final PurchaseRepository purchaseRepository;

    public PaymentService(PaymentRepository paymentRepository,
            SaleRepository saleRepository,
            PurchaseRepository purchaseRepository) {
        this.paymentRepository = paymentRepository;
        this.saleRepository = saleRepository;
        this.purchaseRepository = purchaseRepository;
    }

    public List<Payment> getPaymentsForSale(Long saleId) {
        return paymentRepository.findBySaleId(saleId);
    }

    public List<Payment> getPaymentsForPurchase(Long purchaseId) {
        return paymentRepository.findByPurchaseId(purchaseId);
    }

    public List<Payment> searchPayments(PaymentStatus status, PaymentMethod method, boolean overdue) {
        return paymentRepository.searchPayments(status, method, overdue);
    }

    public List<Payment> getOverduePayments() {
        return paymentRepository.findOverdue(LocalDate.now());
    }

    @Transactional
    public Payment createPayment(CreatePaymentRequest request) {
        if ((request.getSaleId() == null && request.getPurchaseId() == null)
                || (request.getSaleId() != null && request.getPurchaseId() != null)) {
            throw new IllegalArgumentException("Exactly one of saleId or purchaseId must be provided");
        }

        Payment payment = new Payment();
        payment.setAmount(request.getAmount());
        payment.setMethod(PaymentMethod.valueOf(request.getMethod()));
        
        if (request.getDueDate() != null && request.getDueDate().isAfter(LocalDate.now())) {
            payment.setStatus(PaymentStatus.PENDING);
        } else {
            payment.setStatus(PaymentStatus.PAID);
            payment.setPaidDate(LocalDateTime.now());
        }
        
        payment.setDueDate(request.getDueDate());
        payment.setReferenceNumber(request.getReferenceNumber());
        payment.setNotes(request.getNotes());

        if (request.getSaleId() != null) {
            Sale sale = saleRepository.findById(request.getSaleId())
                    .orElseThrow(() -> new ResourceNotFoundException("Sale", "id", request.getSaleId()));
            payment.setSale(sale);
        } else {
            Purchase purchase = purchaseRepository.findById(request.getPurchaseId())
                    .orElseThrow(() -> new ResourceNotFoundException("Purchase", "id", request.getPurchaseId()));
            payment.setPurchase(purchase);
        }

        Payment saved = paymentRepository.save(payment);
        recalculateAggregateStatus(saved);
        return saved;
    }

    @Transactional
    public Payment markPaid(Long id) {
        Payment payment = paymentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Payment", "id", id));
        payment.setPaidDate(LocalDateTime.now());
        payment.setStatus(PaymentStatus.PAID);
        Payment saved = paymentRepository.save(payment);
        recalculateAggregateStatus(saved);
        return saved;
    }

    private void recalculateAggregateStatus(Payment payment) {
        if (payment.getSale() != null) {
            Sale sale = payment.getSale();
            BigDecimal totalPaid = paymentRepository.findBySaleId(sale.getId()).stream()
                    .map(Payment::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            if (totalPaid.compareTo(sale.getTotalAmount()) >= 0) {
                sale.setStatus("PAID");
            } else if (totalPaid.compareTo(BigDecimal.ZERO) > 0) {
                sale.setStatus("PENDING"); // could differentiate PARTIAL if needed
            }
            saleRepository.save(sale);
        } else if (payment.getPurchase() != null) {
            Purchase purchase = payment.getPurchase();
            BigDecimal totalPaid = paymentRepository.findByPurchaseId(purchase.getId()).stream()
                    .map(Payment::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            if (totalPaid.compareTo(purchase.getTotalAmount()) >= 0) {
                purchase.setStatus("COMPLETED"); // Payment complete doesn't change inventory status; uses existing
            } else if (totalPaid.compareTo(BigDecimal.ZERO) > 0) {
                // Could introduce PARTIALLY_PAID status if desired
            }
            purchaseRepository.save(purchase);
        }
    }

    @Transactional
    public void deletePayment(Long id) {
        if (!paymentRepository.existsById(id)) {
            throw new ResourceNotFoundException("Payment", "id", id);
        }
        paymentRepository.deleteById(id);
    }
}
