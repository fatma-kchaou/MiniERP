package tn.minierp.analytics.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Une ligne de vente (produit × quantité), reçue avec RecordSale : base des suggestions et recommandations. */
@Entity
@Table(name = "sale_lines", indexes = {@Index(name = "idx_sale_lines_sale", columnList = "sale_id"),
        @Index(name = "idx_sale_lines_product", columnList = "product_id")})
@Getter
@Setter
@NoArgsConstructor
public class SaleLineRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sale_id", nullable = false)
    private Long saleId;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "product_name", length = 150)
    private String productName;

    @Column(nullable = false)
    private Integer quantity;

    @Column(name = "sale_date", nullable = false)
    private Instant saleDate;
}
