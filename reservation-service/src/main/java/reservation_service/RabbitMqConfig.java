package reservation_service;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reservation's own queue on Charging's event exchange. Billing has a separate queue, so both services receive every
 * ChargingSessionCompleted event. Rejected messages go to Reservation's dead-letter queue.
 */
@Configuration(proxyBeanMethods = false)
public class RabbitMqConfig {

    static final String EXCHANGE = "ev.charging.events";
    static final String ROUTING_KEY = "charging.session.completed";
    static final String QUEUE = "reservation.charging-session-completed";
    static final String DEAD_LETTER_EXCHANGE = "ev.charging.events.dlx";
    static final String DEAD_LETTER_QUEUE = QUEUE + ".dlq";

    @Bean
    public TopicExchange chargingEventsExchange() {
        return ExchangeBuilder.topicExchange(EXCHANGE).durable(true).build();
    }

    @Bean
    public Queue reservationQueue() {
        return QueueBuilder.durable(QUEUE)
                .deadLetterExchange(DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(DEAD_LETTER_QUEUE)
                .build();
    }

    @Bean
    public Binding reservationQueueBinding(Queue reservationQueue, TopicExchange chargingEventsExchange) {
        return BindingBuilder.bind(reservationQueue).to(chargingEventsExchange).with(ROUTING_KEY);
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return ExchangeBuilder.directExchange(DEAD_LETTER_EXCHANGE).durable(true).build();
    }

    @Bean
    public Queue reservationDeadLetterQueue() {
        return QueueBuilder.durable(DEAD_LETTER_QUEUE).build();
    }

    @Bean
    public Binding reservationDeadLetterBinding(Queue reservationDeadLetterQueue, DirectExchange deadLetterExchange) {
        return BindingBuilder.bind(reservationDeadLetterQueue).to(deadLetterExchange).with(DEAD_LETTER_QUEUE);
    }

    /** JSON body -> ChargingSessionCompletedEvent (type inferred from the listener method parameter). */
    @Bean
    public MessageConverter jsonMessageConverter(JsonMapper jsonMapper) {
        return new JacksonJsonMessageConverter(jsonMapper);
    }
}
