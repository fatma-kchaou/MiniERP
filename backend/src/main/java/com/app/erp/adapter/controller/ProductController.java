package com.app.erp.adapter.controller;

import com.app.erp.domain.Product;
import com.app.erp.infrastructure.storage.FileStorageService;
import com.app.erp.usecase.service.ProductService;
import com.app.erp.usecase.service.StockAlertService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;
    private final StockAlertService stockAlertService;
    private final FileStorageService fileStorageService;

    public ProductController(ProductService productService, StockAlertService stockAlertService, FileStorageService fileStorageService) {
        this.productService = productService;
        this.stockAlertService = stockAlertService;
        this.fileStorageService = fileStorageService;
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('ADMIN', 'MANAGER', 'CASHIER')")
    public ResponseEntity<List<Product>> getAllProducts() {
        return ResponseEntity.ok(productService.getAllProducts());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('ADMIN', 'MANAGER', 'CASHIER')")
    public ResponseEntity<Product> getProductById(@PathVariable Long id) {
        return ResponseEntity.ok(productService.getProductById(id));
    }

    @GetMapping("/low-stock")
    @PreAuthorize("hasAnyAuthority('ADMIN', 'MANAGER', 'CASHIER')")
    public ResponseEntity<List<Product>> getLowStockProducts() {
        return ResponseEntity.ok(productService.getLowStockProducts());
    }

    @GetMapping("/barcode/{barcode}")
    @PreAuthorize("hasAnyAuthority('ADMIN', 'MANAGER', 'CASHIER')")
    public ResponseEntity<Product> getProductByBarcode(@PathVariable String barcode) {
        return productService.getProductByBarcode(barcode)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/category/{categoryId}")
    @PreAuthorize("hasAnyAuthority('ADMIN', 'MANAGER', 'CASHIER')")
    public ResponseEntity<List<Product>> getProductsByCategory(@PathVariable Long categoryId) {
        return ResponseEntity.ok(productService.getProductsByCategory(categoryId));
    }

    @GetMapping("/stock-alerts")
    @PreAuthorize("hasAnyAuthority('ADMIN', 'MANAGER', 'CASHIER')")
    public ResponseEntity<List<Map<String, Object>>> getStockAlerts() {
        return ResponseEntity.ok(stockAlertService.getStockAlerts());
    }

    @GetMapping("/stock-alerts/count")
    @PreAuthorize("hasAnyAuthority('ADMIN', 'MANAGER', 'CASHIER')")
    public ResponseEntity<Long> getLowStockCount() {
        return ResponseEntity.ok(stockAlertService.getLowStockCount());
    }

    @PostMapping
    @PreAuthorize("hasAnyAuthority('ADMIN', 'MANAGER')")
    public ResponseEntity<Product> createProduct(@RequestBody Product product) {
        Product saved = productService.createProduct(product);
        return ResponseEntity.ok(saved);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('ADMIN', 'MANAGER')")
    public ResponseEntity<Product> updateProduct(@PathVariable Long id, @RequestBody Product product) {
        Product updated = productService.updateProduct(id, product);
        return ResponseEntity.ok(updated);
    }

    @PostMapping("/{id}/photo")
    @PreAuthorize("hasAnyAuthority('ADMIN', 'MANAGER')")
    public ResponseEntity<Map<String, String>> uploadProductPhoto(
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file) {
        
        Product product = productService.getProductById(id);
        
        // Delete old photo if exists
        if (product.getImageUrl() != null) {
            fileStorageService.deleteFile(product.getImageUrl());
        }
        
        // Store new photo
        String filename = fileStorageService.storeFile(file, "product");
        product.setImageUrl(filename);
        productService.updateProduct(id, product);
        
        Map<String, String> response = new HashMap<>();
        response.put("filename", filename);
        response.put("url", "/api/files/" + filename);
        
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('ADMIN')")
    public ResponseEntity<Void> deleteProduct(@PathVariable Long id) {
        Product product = productService.getProductById(id);
        // Delete product photo if exists
        if (product.getImageUrl() != null) {
            fileStorageService.deleteFile(product.getImageUrl());
        }
        productService.deleteProduct(id);
        return ResponseEntity.ok().build();
    }
}
