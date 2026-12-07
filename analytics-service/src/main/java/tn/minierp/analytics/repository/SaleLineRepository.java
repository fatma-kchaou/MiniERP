package tn.minierp.analytics.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tn.minierp.analytics.domain.SaleLineRecord;

import java.time.Instant;
import java.util.List;

public interface SaleLineRepository extends JpaRepository<SaleLineRecord, Long> {

    @Modifying
    @Query("delete from SaleLineRecord l where l.saleId = :saleId")
    void deleteBySaleId(@Param("saleId") Long saleId);

    /** Quantités vendues par produit depuis une date : [productId, nom, quantité]. */
    @Query("""
            select l.productId, max(l.productName), sum(l.quantity) from SaleLineRecord l
            where l.saleDate >= :since group by l.productId""")
    List<Object[]> quantitiesSince(@Param("since") Instant since);

    /** Produits présents dans les mêmes ventes que :productId : [productId, nom, nombre de ventes communes]. */
    @Query("""
            select other.productId, max(other.productName), count(distinct other.saleId)
            from SaleLineRecord mine, SaleLineRecord other
            where mine.productId = :productId and other.saleId = mine.saleId and other.productId <> :productId
            group by other.productId
            order by count(distinct other.saleId) desc, other.productId""")
    List<Object[]> boughtTogether(@Param("productId") Long productId);
}
