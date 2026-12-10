package edu.yeditepe.comp301.evcharging.billing.messaging;

import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConversionException;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.boot.rabbitmq.autoconfigure.RabbitListenerRetrySettingsCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import tools.jackson.databind.json.JsonMapper;

/**
 * RabbitMQ topology owned by Billing (the consumer):
 * <pre>
 * ev.charging.events (topic) --charging.session.completed--> billing.charging-session-completed
 *                                                              | rejected after retries / invalid
 *                                                              v
 * ev.charging.events.dlx (direct) ---------------------------> billing.charging-session-completed.dlq
 * </pre>
 */
@Configuration(proxyBeanMethods = false)
public class RabbitMqConfig {

    @Bean
    public TopicExchange chargingEventsExchange(BillingMessagingProperties properties) {
        return ExchangeBuilder.topicExchange(properties.exchange()).durable(true).build();
    }

    @Bean
    public Queue billingQueue(BillingMessagingProperties properties) {
        return QueueBuilder.durable(properties.queue())
                .deadLetterExchange(properties.deadLetterExchange())
                .deadLetterRoutingKey(properties.deadLetterQueue())
                .build();
    }

    @Bean
    public Binding billingQueueBinding(Queue billingQueue, TopicExchange chargingEventsExchange,
                                       BillingMessagingProperties properties) {
        return BindingBuilder.bind(billingQueue).to(chargingEventsExchange).with(properties.routingKey());
    }

    @Bean
    public DirectExchange deadLetterExchange(BillingMessagingProperties properties) {
        return ExchangeBuilder.directExchange(properties.deadLetterExchange()).durable(true).build();
    }

    @Bean
    public Queue billingDeadLetterQueue(BillingMessagingProperties properties) {
        return QueueBuilder.durable(properties.deadLetterQueue()).build();
    }

    @Bean
    public Binding billingDeadLetterBinding(Queue billingDeadLetterQueue, DirectExchange deadLetterExchange,
                                            BillingMessagingProperties properties) {
        return BindingBuilder.bind(billingDeadLetterQueue).to(deadLetterExchange).with(properties.deadLetterQueue());
    }

    /** JSON body -> ChargingSessionCompletedEvent (type inferred from the listener method parameter). */
    @Bean
    public MessageConverter jsonMessageConverter(JsonMapper jsonMapper) {
        return new JacksonJsonMessageConverter(jsonMapper);
    }

    /**
     * Retry only failures that may be transient (for example the database being briefly unavailable).
     * Invalid or unreadable messages fail immediately and go to the dead-letter queue.
     */
    @Bean
    public RabbitListenerRetrySettingsCustomizer retryOnlyTransientFailures() {
        return settings -> settings.setExceptionPredicate(RabbitMqConfig::isRetryable);
    }

    static boolean isRetryable(Throwable failure) {
        for (Throwable current = failure; current != null; current = current.getCause()) {
            if (current instanceof AmqpRejectAndDontRequeueException
                    || current instanceof MessageConversionException) {
                return false;
            }
            if (current.getCause() == current) {
                break;
            }
        }
        return true;
    }
}
