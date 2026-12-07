package tn.minierp.inventory.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "products")
@Getter
@Setter
@NoArgsConstructor
public class Product {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Code article ou code-barres, unique. */
    @Column(nullable = false, unique = true, length = 50)
    private String sku;

    @Column(nullable = false, length = 150)
    private String name;

    private String description;

    /** Prix de vente HT. */
    @Column(nullable = false, precision = 14, scale = 3)
    private BigDecimal price;

    /** Prix d'achat HT. */
    @Column(name = "cost_price", precision = 14, scale = 3)
    private BigDecimal costPrice;

    /** Quantité en stock. Elle n'est modifiée que par les RPC gRPC ReserveStock / AddStock. */
    @Column(name = "stock_quantity", nullable = false)
    private Integer stockQuantity = 0;

    /** Seuil d'alerte de stock bas (flux gRPC WatchLowStock). */
    @Column(name = "min_stock_level", nullable = false)
    private Integer minStockLevel = 5;

    /** Image affichée dans la boutique en ligne (URL absolue ou chemin). */
    @Column(name = "image_url", length = 500)
    private String imageUrl;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;

    public boolean isLowStock() {
        return stockQuantity <= minStockLevel;
    }
}
