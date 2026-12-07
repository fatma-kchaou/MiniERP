package com.app.erp.adapter.repository;

import com.app.erp.domain.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {

    @Query("SELECT p FROM Product p WHERE p.stockQuantity < 10")
    List<Product> findLowStockProducts();

    @Query("SELECT p FROM Product p WHERE p.minStockLevel IS NOT NULL AND p.stockQuantity <= p.minStockLevel")
    List<Product> findProductsBelowMinStock();

    Optional<Product> findByBarcode(String barcode);

    List<Product> findByCategoryId(Long categoryId);
}
