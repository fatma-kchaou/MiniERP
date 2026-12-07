package tn.minierp.purchase.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import tn.minierp.purchase.domain.Purchase;
import tn.minierp.purchase.domain.PurchaseStatus;

import java.util.List;
import java.util.Optional;

public interface PurchaseRepository extends JpaRepository<Purchase, Long> {
    @EntityGraph(attributePaths = {"supplier", "items"})
    List<Purchase> findAllByOrderByOrderDateDesc();

    @EntityGraph(attributePaths = {"supplier", "items"})
    List<Purchase> findByStatusOrderByOrderDateDesc(PurchaseStatus status);

    @EntityGraph(attributePaths = {"supplier", "items"})
    Optional<Purchase> findWithItemsById(Long id);

    boolean existsBySupplierId(Long supplierId);
}
