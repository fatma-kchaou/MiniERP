package com.app.erp.usecase.service;

import com.app.erp.adapter.repository.ProductRepository;
import com.app.erp.domain.Product;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class StockAlertService {

    private final ProductRepository productRepository;

    public StockAlertService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    /**
     * Get all products that are below their minimum stock level
     */
    public List<Product> getLowStockProducts() {
        return productRepository.findProductsBelowMinStock();
    }

    /**
     * Get stock alerts with detailed information
     */
    public List<Map<String, Object>> getStockAlerts() {
        List<Product> lowStockProducts = getLowStockProducts();

        return lowStockProducts.stream().map(product -> {
            Map<String, Object> alert = new HashMap<>();
            alert.put("id", product.getId());
            alert.put("name", product.getName());
            alert.put("currentStock", product.getStockQuantity());
            alert.put("minStockLevel", product.getMinStockLevel());
            alert.put("category", product.getCategory() != null ? product.getCategory().getName() : null);

            // Calculate severity based on how far below minimum
            int shortage = product.getMinStockLevel() - product.getStockQuantity();
            String severity;
            if (product.getStockQuantity() == 0) {
                severity = "critical"; // Out of stock
            } else if (shortage > product.getMinStockLevel() * 0.5) {
                severity = "high"; // More than 50% below minimum
            } else {
                severity = "medium"; // Below minimum but not critical
            }
            alert.put("severity", severity);
            alert.put("shortage", shortage);

            return alert;
        }).collect(Collectors.toList());
    }

    /**
     * Get count of products with low stock
     */
    public long getLowStockCount() {
        return getLowStockProducts().size();
    }

    /**
     * Check if a specific product is low on stock
     */
    public boolean isProductLowStock(Long productId) {
        return productRepository.findById(productId)
                .map(Product::isLowStock)
                .orElse(false);
    }
}
