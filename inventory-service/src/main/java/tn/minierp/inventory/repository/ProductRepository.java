package tn.minierp.inventory.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tn.minierp.inventory.domain.Product;

import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {

    @EntityGraph(attributePaths = "category")
    @Query("""
            select p from Product p
            where (:categoryId is null or p.category.id = :categoryId)
              and (cast(:search as String) is null or lower(p.name) like lower(concat('%', cast(:search as String), '%')) or lower(p.sku) = lower(cast(:search as String)))
              and (:lowStock = false or p.stockQuantity <= p.minStockLevel)
            order by p.name""")
    List<Product> search(@Param("categoryId") Long categoryId, @Param("search") String search,
                         @Param("lowStock") boolean lowStock);

    /** Boutique en ligne : recherche paginée (nom ou description), filtre par catégorie. */
    // :search est déjà en minuscules. Un MOT du nom du produit ou de la catégorie doit COMMENCER par :search
    // (« m » → Maison, Montres, Machine…). Si :deep (3 lettres ou plus), on cherche aussi DANS la description et le SKU.
    String SHOP_WHERE = """
             where (:categoryId is null or c.id = :categoryId)
               and (cast(:search as String) is null
                    or lower(p.name) like concat(cast(:search as String), '%')
                    or lower(p.name) like concat('% ', cast(:search as String), '%')
                    or lower(c.name) like concat(cast(:search as String), '%')
                    or lower(c.name) like concat('% ', cast(:search as String), '%')
                    or (:deep = true and (lower(p.description) like concat('%', cast(:search as String), '%')
                                          or lower(p.sku) like concat('%', cast(:search as String), '%'))))""";

    @EntityGraph(attributePaths = "category")
    @Query(value = "select p from Product p left join p.category c " + SHOP_WHERE,
            countQuery = "select count(p) from Product p left join p.category c " + SHOP_WHERE)
    Page<Product> shopSearch(@Param("categoryId") Long categoryId, @Param("search") String search,
                             @Param("deep") boolean deep, Pageable pageable);

    long countByCategoryId(Long categoryId);

    @EntityGraph(attributePaths = "category")
    Optional<Product> findWithCategoryById(Long id);

    /** Verrou pessimiste (SELECT ... FOR UPDATE) pour modifier le stock sans conflit. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.id = :id")
    Optional<Product> findByIdForUpdate(@Param("id") Long id);

    boolean existsBySkuIgnoreCase(String sku);

    boolean existsByCategoryId(Long categoryId);
}
