package tn.minierp.analytics.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Contrat de l'événement « VenteCreee » publié par sales-service dans RabbitMQ (copie côté consommateur,
 * comme les fichiers .proto copiés dans chaque service). Un champ inconnu ajouté plus tard est ignoré.
 */
@com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown = true)
public record VenteCreeeEvent(String eventId, String type, Long saleId, String invoiceNumber, String channel,
                              String clientName, String clientEmail, BigDecimal totalTtc, String fiscalStatus,
                              Instant occurredAt, List<Line> items) {

    @com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown = true)
    public record Line(String productName, int quantity) {
    }
}
