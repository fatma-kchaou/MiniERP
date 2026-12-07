package tn.minierp.einvoice.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

/** Facture déclarée à la plateforme fiscale simulée (opération SOAP DeclarerFacture). */
@Entity
@Table(name = "declarations")
@Getter
@Setter
@NoArgsConstructor
public class Declaration {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "declaration_number", nullable = false, unique = true, length = 40)
    private String declarationNumber;

    @Column(name = "invoice_number", nullable = false, unique = true, length = 30)
    private String invoiceNumber;

    @Column(name = "seller_tax_id", nullable = false, length = 30)
    private String sellerTaxId;

    @Column(name = "total_ht", precision = 14, scale = 3)
    private BigDecimal totalHt;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(name = "declared_at", nullable = false)
    private Instant declaredAt = Instant.now();
}
