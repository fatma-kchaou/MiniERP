package tn.minierp.analytics.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

/** Une vente enregistrée pour les statistiques (alimentée par le RPC gRPC RecordSale). */
@Entity
@Table(name = "sale_records")
@Getter
@Setter
@NoArgsConstructor
public class SaleRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sale_id", nullable = false, unique = true)
    private Long saleId;

    @Column(name = "invoice_number", length = 30)
    private String invoiceNumber;

    @Column(name = "total_ht", precision = 14, scale = 3)
    private BigDecimal totalHt;

    @Column(name = "total_tva", precision = 14, scale = 3)
    private BigDecimal totalTva;

    @Column(name = "total_ttc", precision = 14, scale = 3)
    private BigDecimal totalTtc;

    @Column(name = "sale_date", nullable = false)
    private Instant saleDate;
}
