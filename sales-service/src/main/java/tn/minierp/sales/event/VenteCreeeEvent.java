package tn.minierp.sales.event;

import tn.minierp.sales.domain.Sale;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Événement « VenteCreee » publié dans RabbitMQ (exchange minierp.events, clé vente.creee) après chaque vente
 * caisse ou commande en ligne. C'est le CONTRAT de l'événement : analytics-service possède la même structure.
 *
 * @param eventId identifiant unique : le consommateur s'en sert pour ignorer un doublon (livraison « au moins une fois »)
 */
public record VenteCreeeEvent(String eventId, String type, Long saleId, String invoiceNumber, String channel,
                              String clientName, String clientEmail, BigDecimal totalTtc, String fiscalStatus,
                              Instant occurredAt, List<Line> items) {

    public static final String TYPE = "VenteCreee";

    public record Line(String productName, int quantity) {
    }

    /** Construit l'événement depuis la vente enregistrée (aucune donnée sensible : pas de matricule ni de prix d'achat). */
    public static VenteCreeeEvent of(Sale s) {
        String email = s.getCustomerEmail() != null ? s.getCustomerEmail()
                : s.getClient() != null ? s.getClient().getEmail() : null;
        return new VenteCreeeEvent(UUID.randomUUID().toString(), TYPE, s.getId(), s.getInvoiceNumber(),
                s.getChannel() == null ? null : s.getChannel().name(),
                s.getClient() == null ? null : s.getClient().getName(), email, s.getTotalTtc(),
                s.getFiscalStatus() == null ? null : s.getFiscalStatus().name(), s.getSaleDate(),
                s.getItems().stream().map(i -> new Line(i.getProductName(), i.getQuantity())).toList());
    }
}
