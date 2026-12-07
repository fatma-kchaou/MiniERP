package tn.minierp.sales.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Messagerie asynchrone (RabbitMQ) : sales-service PUBLIE les événements de vente.
 *
 * exchange « minierp.events » (type topic) --vente.creee--> file « analytics.ventes » (lue par analytics-service)
 *
 * La file est aussi déclarée ici (déclaration idempotente, identique côté analytics) : ainsi, même si analytics-service
 * n'a jamais démarré, les événements sont gardés dans la file au lieu d'être perdus.
 */
@Configuration
public class RabbitConfig {

    public static final String EXCHANGE = "minierp.events";
    public static final String VENTE_CREEE = "vente.creee";
    public static final String QUEUE_ANALYTICS_VENTES = "analytics.ventes";

    @Bean
    TopicExchange eventsExchange() {
        return new TopicExchange(EXCHANGE, true, false);                // durable : survit au redémarrage du broker
    }

    @Bean
    Queue analyticsVentesQueue() {
        return QueueBuilder.durable(QUEUE_ANALYTICS_VENTES).build();
    }

    @Bean
    Binding analyticsVentesBinding(Queue analyticsVentesQueue, TopicExchange eventsExchange) {
        return BindingBuilder.bind(analyticsVentesQueue).to(eventsExchange).with(VENTE_CREEE);
    }

    /** Messages en JSON (lisibles dans l'interface RabbitMQ, indépendants du langage). */
    @Bean
    MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
