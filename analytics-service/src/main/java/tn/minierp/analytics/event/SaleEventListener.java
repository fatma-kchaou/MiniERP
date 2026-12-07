package tn.minierp.analytics.event;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.minierp.analytics.config.RabbitConfig;

/**
 * Abonné RabbitMQ : lit la file « analytics.ventes » (événements VenteCreee publiés par sales-service).
 * Si analytics-service est arrêté, les messages attendent dans la file et sont traités à son redémarrage.
 */
@Component
public class SaleEventListener {

    private final SaleNotificationService notifications;

    public SaleEventListener(SaleNotificationService notifications) {
        this.notifications = notifications;
    }

    @RabbitListener(queues = RabbitConfig.QUEUE_ANALYTICS_VENTES)
    public void onVenteCreee(VenteCreeeEvent event) {
        notifications.handle(event);
    }
}
