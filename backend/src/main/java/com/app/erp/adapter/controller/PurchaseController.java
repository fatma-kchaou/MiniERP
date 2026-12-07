package com.app.erp.adapter.controller;

import com.app.erp.domain.Purchase;
import com.app.erp.usecase.dto.CreatePurchaseRequest;
import com.app.erp.usecase.service.PurchaseService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/purchases")
@CrossOrigin(origins = "*")
public class PurchaseController {

    private final PurchaseService purchaseService;

    public PurchaseController(PurchaseService purchaseService) {
        this.purchaseService = purchaseService;
    }

    @GetMapping
    public ResponseEntity<List<Purchase>> getAllPurchases(@RequestParam(required = false) String status,
            @RequestParam(required = false) Long supplierId,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to) {
        return ResponseEntity.ok(purchaseService.searchPurchases(status, supplierId, from, to));
    }

    @GetMapping("/{id}")
    public ResponseEntity<Purchase> getPurchaseById(@PathVariable Long id) {
        return ResponseEntity.ok(purchaseService.getPurchaseById(id));
    }

    @PostMapping
    public ResponseEntity<Purchase> createPurchase(@Valid @RequestBody CreatePurchaseRequest request, Authentication authentication) {
        Purchase purchase = purchaseService.createPurchase(request, authentication.getName());
        return ResponseEntity.ok(purchase);
    }

    @PutMapping("/{id}/complete")
    public ResponseEntity<Purchase> completePurchase(@PathVariable Long id) {
        Purchase purchase = purchaseService.completePurchase(id);
        return ResponseEntity.ok(purchase);
    }

    @PutMapping("/{id}/cancel")
    public ResponseEntity<Purchase> cancelPurchase(@PathVariable Long id) {
        Purchase purchase = purchaseService.cancelPurchase(id);
        return ResponseEntity.ok(purchase);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deletePurchase(@PathVariable Long id) {
        purchaseService.deletePurchase(id);
        return ResponseEntity.noContent().build();
    }
}
