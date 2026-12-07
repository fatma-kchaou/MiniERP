package tn.minierp.sales.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tn.minierp.sales.config.RabbitConfig;
import tn.minierp.sales.domain.Sale;

import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/**
 * Publie l'événement VenteCreee dans RabbitMQ (Publish/Subscribe).
 *
 * - APRÈS le commit de la vente : on n'annonce jamais une vente qui serait finalement annulée par un rollback.
 * - Dans un fil séparé : la caisse n'attend jamais RabbitMQ.
 * - Si RabbitMQ est en panne : l'erreur est journalisée et la vente reste valide (la messagerie n'est pas critique).
 */
@Component
public class SaleEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(SaleEventPublisher.class);

    private final RabbitTemplate rabbit;
    private final boolean enabled;
    private final Executor executor;

    @Autowired
    public SaleEventPublisher(RabbitTemplate rabbit, @Value("${EVENTS_ENABLED:true}") boolean enabled) {
        this(rabbit, enabled, Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "events-publisher");
            t.setDaemon(true);
            return t;
        }));
    }

    /** Constructeur des tests (exécuteur synchrone). */
    SaleEventPublisher(RabbitTemplate rabbit, boolean enabled, Executor executor) {
        this.rabbit = rabbit;
        this.enabled = enabled;
        this.executor = executor;
    }

    public void venteCreee(Sale sale) {
        if (!enabled) {
            return;
        }
        VenteCreeeEvent event = VenteCreeeEvent.of(sale);             // construit maintenant, pendant la transaction
        Runnable send = () -> publish(event);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    executor.execute(send);
                }
            });
        } else {
            executor.execute(send);
        }
    }

    void publish(VenteCreeeEvent event) {
        try {
            rabbit.convertAndSend(RabbitConfig.EXCHANGE, RabbitConfig.VENTE_CREEE, event);
            log.info("Événement {} publié dans RabbitMQ : facture {}, {} TND", event.type(), event.invoiceNumber(),
                    event.totalTtc());
        } catch (AmqpException e) {
            log.warn("RabbitMQ indisponible : événement {} de la facture {} non publié ({}) ; la vente reste valide",
                    event.type(), event.invoiceNumber(), e.getMessage());
        }
    }
}
