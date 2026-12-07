package tn.minierp.sales.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "clients")
@Getter
@Setter
@NoArgsConstructor
public class Client {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(unique = true, length = 150)
    private String email;

    @Column(length = 30)
    private String phone;

    private String address;

    /** Matricule fiscal (utile pour la facture électronique au Suivi 2). */
    @Column(name = "fiscal_number", length = 30)
    private String fiscalNumber;
}
