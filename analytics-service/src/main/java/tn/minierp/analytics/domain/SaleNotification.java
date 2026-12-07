package tn.minierp.analytics.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Journal des événements VenteCreee reçus de RabbitMQ, avec la notification (e-mail simulé) préparée pour le client.
 * Stocké en base (et non en mémoire) : le service reste sans état.
 */
@Entity
@Table(name = "sale_notifications")
@Getter
@Setter
@NoArgsConstructor
public class SaleNotification {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Identifiant unique de l'événement : un message livré deux fois n'est traité qu'une fois (idempotence). */
    @Column(name = "event_id", nullable = false, unique = true, length = 64)
    private String eventId;

    @Column(name = "sale_id")
    private Long saleId;

    @Column(name = "invoice_number", length = 30)
    private String invoiceNumber;

    @Column(length = 10)
    private String channel;

    @Column(name = "client_name", length = 120)
    private String clientName;

    @Column(name = "client_email", length = 150)
    private String clientEmail;

    @Column(name = "total_ttc", precision = 14, scale = 3)
    private BigDecimal totalTtc;

    @Column(name = "occurred_at")
    private Instant occurredAt;

    @Column(name = "received_at", nullable = false)
    private Instant receivedAt;

    @Column(length = 1000)
    private String message;
}
