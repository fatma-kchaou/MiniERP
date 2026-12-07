package tn.minierp.purchase.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.minierp.purchase.domain.Supplier;

import java.util.List;

public interface SupplierRepository extends JpaRepository<Supplier, Long> {
    List<Supplier> findByNameContainingIgnoreCaseOrderByName(String name);
    boolean existsByEmailIgnoreCase(String email);
}
