package edu.yeditepe.comp301.evcharging.charging.messaging;

import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The publisher declares only the exchange. Billing Service (the consumer) declares and binds its own queue,
 * so a message published before Billing has started is returned as unroutable and stays PENDING in the outbox.
 */
@Configuration(proxyBeanMethods = false)
public class RabbitMqConfig {

    @Bean
    public TopicExchange chargingEventsExchange(ChargingMessagingProperties properties) {
        return ExchangeBuilder.topicExchange(properties.exchange()).durable(true).build();
    }
}
