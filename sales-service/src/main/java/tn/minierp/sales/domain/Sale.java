package tn.minierp.sales.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "sales")
@Getter
@Setter
@NoArgsConstructor
public class Sale {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "invoice_number", unique = true, length = 30)
    private String invoiceNumber;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "client_id")
    private Client client;

    /** E-mail du caissier, transmis par la gateway (X-User-Email). */
    @Column(name = "cashier_email", length = 150)
    private String cashierEmail;

    @Column(name = "sale_date", nullable = false)
    private Instant saleDate = Instant.now();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SaleStatus status = SaleStatus.VALIDEE;

    @Column(name = "total_ht", precision = 14, scale = 3)
    private BigDecimal totalHt;

    @Column(name = "total_tva", precision = 14, scale = 3)
    private BigDecimal totalTva;

    @Column(name = "stamp_duty", precision = 14, scale = 3)
    private BigDecimal stampDuty;

    @Column(name = "total_ttc", precision = 14, scale = 3)
    private BigDecimal totalTtc;

    /** POS (caisse) ou ONLINE (boutique en ligne). Les anciennes ventes ont la valeur null = POS. */
    @Enumerated(EnumType.STRING)
    @Column(length = 10, columnDefinition = "varchar(10)")
    private SaleChannel channel = SaleChannel.POS;

    /** Compte client (e-mail du jeton CUSTOMER) propriétaire d'une commande en ligne. */
    @Column(name = "customer_email", length = 150)
    private String customerEmail;

    /** Déclaration fiscale (Suivi 2 : appel SOAP vers einvoice-service). */
    @Enumerated(EnumType.STRING)
    @Column(name = "fiscal_status", length = 30)
    private FiscalStatus fiscalStatus;

    @Column(name = "declaration_number", length = 40)
    private String declarationNumber;

    @Column(name = "fiscal_message")
    private String fiscalMessage;

    @OneToMany(mappedBy = "sale", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<SaleItem> items = new ArrayList<>();

    public void addItem(SaleItem item) {
        item.setSale(this);
        items.add(item);
    }
}
