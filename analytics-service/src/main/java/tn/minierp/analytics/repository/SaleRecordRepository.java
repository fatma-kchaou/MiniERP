package tn.minierp.analytics.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tn.minierp.analytics.domain.SaleRecord;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface SaleRecordRepository extends JpaRepository<SaleRecord, Long> {

    Optional<SaleRecord> findBySaleId(Long saleId);

    long countBySaleDateGreaterThanEqualAndSaleDateLessThan(Instant from, Instant to);

    @Query("select coalesce(sum(r.totalHt), 0) from SaleRecord r where r.saleDate >= :from and r.saleDate < :to")
    BigDecimal sumHt(@Param("from") Instant from, @Param("to") Instant to);

    @Query("select coalesce(sum(r.totalTva), 0) from SaleRecord r where r.saleDate >= :from and r.saleDate < :to")
    BigDecimal sumTva(@Param("from") Instant from, @Param("to") Instant to);

    @Query("select coalesce(sum(r.totalTtc), 0) from SaleRecord r where r.saleDate >= :from and r.saleDate < :to")
    BigDecimal sumTtc(@Param("from") Instant from, @Param("to") Instant to);

    // ---- Partie IA ----

    /** Toutes les ventes d'une période, dans l'ordre chronologique (série temporelle pour la prévision). */
    List<SaleRecord> findBySaleDateGreaterThanEqualAndSaleDateLessThanOrderBySaleDateAsc(Instant from, Instant to);

    /** Données de démonstration : elles ont un sale_id négatif (jamais utilisé par une vraie vente).
     *  Suppression en une seule requête SQL (exécutée tout de suite, avant de recréer des données de démo). */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from SaleRecord r where r.saleId < :limit")
    int deleteBySaleIdLessThan(@Param("limit") Long limit);
}
