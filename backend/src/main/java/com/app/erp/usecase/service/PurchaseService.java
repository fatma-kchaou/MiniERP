package com.app.erp.usecase.service;

import com.app.erp.adapter.repository.ProductRepository;
import com.app.erp.adapter.repository.PurchaseRepository;
import com.app.erp.adapter.repository.SupplierRepository;
import com.app.erp.adapter.repository.UserRepository;
import com.app.erp.domain.Purchase;
import com.app.erp.domain.PurchaseItem;
import com.app.erp.usecase.dto.CreatePurchaseRequest;
import com.app.erp.usecase.dto.PurchaseItemRequest;
import com.app.erp.usecase.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class PurchaseService {

    private final PurchaseRepository purchaseRepository;
    private final ProductRepository productRepository;
    private final SupplierRepository supplierRepository;
    private final UserRepository userRepository;

    public PurchaseService(PurchaseRepository purchaseRepository,
            ProductRepository productRepository,
            SupplierRepository supplierRepository,
            UserRepository userRepository) {
        this.purchaseRepository = purchaseRepository;
        this.productRepository = productRepository;
        this.supplierRepository = supplierRepository;
        this.userRepository = userRepository;
    }

    public List<Purchase> getAllPurchases() {
        return purchaseRepository.findAll();
    }

    public List<Purchase> searchPurchases(String status, Long supplierId, String from, String to) {
        // basic in-memory filter for now (could move to repository queries for efficiency)
        var all = purchaseRepository.findAll();
        return all.stream()
                .filter(p -> status == null || p.getStatus().equalsIgnoreCase(status))
                .filter(p -> supplierId == null || (p.getSupplier() != null && p.getSupplier().getId().equals(supplierId)))
                .filter(p -> {
                    if (from == null && to == null) {
                        return true;
                    }
                    var date = p.getPurchaseDate();
                    if (date == null) {
                        return false;
                    }
                    if (from != null) {
                        var fromDt = java.time.LocalDate.parse(from).atStartOfDay();
                        if (date.isBefore(fromDt)) {
                            return false;
                        }
                    }
                    if (to != null) {
                        var toDt = java.time.LocalDate.parse(to).atTime(23, 59, 59);
                        if (date.isAfter(toDt)) {
                            return false;
                        }
                    }
                    return true;
                })
                .toList();
    }

    public Purchase getPurchaseById(Long id) {
        return purchaseRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase", "id", id));
    }

    @Transactional
    public Purchase createPurchase(CreatePurchaseRequest request, String username) {
        Purchase purchase = new Purchase();

        var supplier = supplierRepository.findById(request.getSupplierId())
                .orElseThrow(() -> new ResourceNotFoundException("Supplier", "id", request.getSupplierId()));
        purchase.setSupplier(supplier);

        var user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User", "username", username));
        purchase.setUser(user);

        purchase.setPurchaseDate(LocalDateTime.now());
        purchase.setStatus("PENDING");

        BigDecimal total = BigDecimal.ZERO;
        List<PurchaseItem> items = new ArrayList<>();

        for (PurchaseItemRequest itemRequest : request.getItems()) {
            var product = productRepository.findById(itemRequest.getProductId())
                    .orElseThrow(() -> new ResourceNotFoundException("Product", "id", itemRequest.getProductId()));

            PurchaseItem item = new PurchaseItem();
            item.setPurchase(purchase);
            item.setProduct(product);
            item.setQuantity(itemRequest.getQuantity());
            item.setUnitCost(itemRequest.getUnitCost());

            BigDecimal subTotal = itemRequest.getUnitCost()
                    .multiply(BigDecimal.valueOf(itemRequest.getQuantity()));
            item.setSubTotal(subTotal);

            items.add(item);
            total = total.add(subTotal);
        }

        purchase.setItems(items);
        purchase.setTotalAmount(total);

        return purchaseRepository.save(purchase);
    }

    @Transactional
    public Purchase completePurchase(Long id) {
        Purchase purchase = purchaseRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase", "id", id));

        purchase.setStatus("COMPLETED");

        // Update product stock quantities
        for (PurchaseItem item : purchase.getItems()) {
            var product = item.getProduct();
            product.setStockQuantity(product.getStockQuantity() + item.getQuantity());
            productRepository.save(product);
        }

        return purchaseRepository.save(purchase);
    }

    @Transactional
    public Purchase cancelPurchase(Long id) {
        Purchase purchase = purchaseRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase", "id", id));

        purchase.setStatus("CANCELLED");
        return purchaseRepository.save(purchase);
    }

    @Transactional
    public void deletePurchase(Long id) {
        if (!purchaseRepository.existsById(id)) {
            throw new ResourceNotFoundException("Purchase", "id", id);
        }
        purchaseRepository.deleteById(id);
    }
}
