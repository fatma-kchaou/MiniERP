package com.app.erp.adapter.controller;

import com.app.erp.domain.Payment;
import com.app.erp.domain.PaymentMethod;
import com.app.erp.domain.PaymentStatus;
import com.app.erp.usecase.dto.CreatePaymentRequest;
import com.app.erp.usecase.service.PaymentService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/payments")
@CrossOrigin(origins = "*")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @GetMapping("/sales/{saleId}")
    @PreAuthorize("hasAnyAuthority('ADMIN','MANAGER','CASHIER')")
    public ResponseEntity<List<Payment>> getPaymentsForSale(@PathVariable Long saleId) {
        return ResponseEntity.ok(paymentService.getPaymentsForSale(saleId));
    }

    @GetMapping("/purchases/{purchaseId}")
    @PreAuthorize("hasAnyAuthority('ADMIN','MANAGER')")
    public ResponseEntity<List<Payment>> getPaymentsForPurchase(@PathVariable Long purchaseId) {
        return ResponseEntity.ok(paymentService.getPaymentsForPurchase(purchaseId));
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('ADMIN','MANAGER')")
    public ResponseEntity<List<Payment>> searchPayments(@RequestParam(required = false) PaymentStatus status,
            @RequestParam(required = false) PaymentMethod method,
            @RequestParam(defaultValue = "false") boolean overdue) {
        return ResponseEntity.ok(paymentService.searchPayments(status, method, overdue));
    }

    @GetMapping("/overdue")
    @PreAuthorize("hasAnyAuthority('ADMIN','MANAGER')")
    public ResponseEntity<List<Payment>> getOverduePayments() {
        return ResponseEntity.ok(paymentService.getOverduePayments());
    }

    @PostMapping
    @PreAuthorize("hasAnyAuthority('ADMIN','MANAGER','CASHIER')")
    public ResponseEntity<Payment> createPayment(@Valid @RequestBody CreatePaymentRequest request) {
        return ResponseEntity.ok(paymentService.createPayment(request));
    }

    @PutMapping("/{id}/mark-paid")
    @PreAuthorize("hasAnyAuthority('ADMIN','MANAGER','CASHIER')")
    public ResponseEntity<Payment> markPaid(@PathVariable Long id) {
        return ResponseEntity.ok(paymentService.markPaid(id));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('ADMIN')")
    public ResponseEntity<Void> deletePayment(@PathVariable Long id) {
        paymentService.deletePayment(id);
        return ResponseEntity.noContent().build();
    }
}
