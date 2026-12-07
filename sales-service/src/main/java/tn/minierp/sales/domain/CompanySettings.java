package tn.minierp.sales.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * Informations de l'entreprise (une seule ligne, id = 1) : en-tête des factures et matricule fiscal
 * envoyé à la plateforme fiscale (SOAP DeclarerFacture). Modifiables par un ADMIN.
 */
@Entity
@Table(name = "company_settings")
@Getter
@Setter
@NoArgsConstructor
public class CompanySettings {
    public static final long SINGLETON_ID = 1L;

    @Id
    private Long id = SINGLETON_ID;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(length = 255)
    private String address;

    /** Matricule fiscal, au format accepté par la plateforme (ex. 1234567A/M/A/000). */
    @Column(name = "fiscal_number", nullable = false, length = 30)
    private String fiscalNumber;

    @Column(name = "trade_register", length = 60)
    private String tradeRegister;

    @Column(length = 60)
    private String capital;

    @Column(length = 30)
    private String phone;

    @Column(length = 150)
    private String email;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @Column(name = "updated_by", length = 150)
    private String updatedBy;
}
