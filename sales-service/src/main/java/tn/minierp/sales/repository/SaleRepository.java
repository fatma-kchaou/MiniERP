package tn.minierp.sales.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import tn.minierp.sales.domain.Sale;

import java.util.List;
import java.util.Optional;

public interface SaleRepository extends JpaRepository<Sale, Long> {
    @EntityGraph(attributePaths = {"client", "items"})
    List<Sale> findAllByOrderBySaleDateDesc();

    @EntityGraph(attributePaths = {"client", "items"})
    List<Sale> findByClientIdOrderBySaleDateDesc(Long clientId);

    @EntityGraph(attributePaths = {"client", "items"})
    Optional<Sale> findWithItemsById(Long id);

    boolean existsByClientId(Long clientId);

    /** Commandes en ligne d'un client, les plus récentes d'abord. */
    @EntityGraph(attributePaths = {"client", "items"})
    List<Sale> findByCustomerEmailIgnoreCaseOrderBySaleDateDesc(String customerEmail);
}
