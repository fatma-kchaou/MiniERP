package tn.minierp.analytics.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.minierp.analytics.domain.SaleNotification;
import tn.minierp.analytics.repository.SaleNotificationRepository;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Traite l'événement VenteCreee : prépare la notification du client (e-mail simulé, écrit dans les logs)
 * et l'enregistre dans le journal. Idempotent : un même eventId n'est traité qu'une seule fois.
 */
@Service
public class SaleNotificationService {

    private static final Logger log = LoggerFactory.getLogger(SaleNotificationService.class);

    private final SaleNotificationRepository repository;

    public SaleNotificationService(SaleNotificationRepository repository) {
        this.repository = repository;
    }

    /** @return true si l'événement a été traité, false si c'était un doublon (ignoré) */
    @Transactional
    public boolean handle(VenteCreeeEvent e) {
        if (e == null || e.eventId() == null || e.eventId().isBlank()) {
            throw new IllegalArgumentException("Événement VenteCreee sans eventId");
        }
        if (repository.existsByEventId(e.eventId())) {
            log.info("Événement {} déjà traité (doublon) : ignoré", e.eventId());
            return false;
        }
        String message = message(e);
        SaleNotification n = new SaleNotification();
        n.setEventId(e.eventId());
        n.setSaleId(e.saleId());
        n.setInvoiceNumber(e.invoiceNumber());
        n.setChannel(e.channel());
        n.setClientName(e.clientName());
        n.setClientEmail(e.clientEmail());
        n.setTotalTtc(e.totalTtc());
        n.setOccurredAt(e.occurredAt());
        n.setReceivedAt(Instant.now());
        n.setMessage(message);
        repository.save(n);
        log.info("[E-mail simulé] à {} : {}", e.clientEmail() == null ? "(pas d'e-mail)" : e.clientEmail(), message);
        return true;
    }

    static String message(VenteCreeeEvent e) {
        String articles = e.items() == null ? "" : e.items().stream()
                .map(l -> l.quantity() + " × " + l.productName()).collect(Collectors.joining(", "));
        String bonjour = e.clientName() == null ? "Bonjour" : "Bonjour " + e.clientName();
        String canal = "ONLINE".equals(e.channel()) ? "votre commande en ligne" : "votre achat en magasin";
        return String.format(Locale.FRENCH, "%s, merci pour %s (facture %s) : %s. Total : %s TND TTC.",
                bonjour, canal, e.invoiceNumber(), articles, e.totalTtc());
    }

    public List<SaleNotification> latest(int limit) {
        return repository.findAllByOrderByReceivedAtDesc(PageRequest.of(0, Math.max(1, Math.min(limit, 100))));
    }
}
