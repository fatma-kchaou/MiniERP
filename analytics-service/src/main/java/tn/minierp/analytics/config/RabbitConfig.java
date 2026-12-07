package tn.minierp.analytics.config;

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
 * Messagerie asynchrone (RabbitMQ) : analytics-service S'ABONNE aux événements de vente.
 * Mêmes noms que dans sales-service (la déclaration est idempotente : le premier qui démarre crée la file).
 */
@Configuration
public class RabbitConfig {

    public static final String EXCHANGE = "minierp.events";
    public static final String VENTE_CREEE = "vente.creee";
    public static final String QUEUE_ANALYTICS_VENTES = "analytics.ventes";

    @Bean
    TopicExchange eventsExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    Queue analyticsVentesQueue() {
        return QueueBuilder.durable(QUEUE_ANALYTICS_VENTES).build();
    }

    @Bean
    Binding analyticsVentesBinding(Queue analyticsVentesQueue, TopicExchange eventsExchange) {
        return BindingBuilder.bind(analyticsVentesQueue).to(eventsExchange).with(VENTE_CREEE);
    }

    /**
     * JSON -> record Java du type du paramètre de l'écouteur : on ignore le nom de classe Java de l'émetteur
     * (sales-service a son propre package), seul le contenu JSON forme le contrat.
     */
    @Bean
    MessageConverter jsonMessageConverter() {
        Jackson2JsonMessageConverter converter = new Jackson2JsonMessageConverter();
        converter.setAlwaysConvertToInferredType(true);
        return converter;
    }
}
