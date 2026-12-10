package edu.yeditepe.comp301.evcharging.charging.messaging;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.core.ReturnedMessage;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Component;

/**
 * Publishes PENDING outbox events to RabbitMQ.
 *
 * <p>An event is marked SENT only when the broker confirms it (publisher confirm = ack) AND routed it to at least
 * one queue (mandatory flag, no return). Otherwise the event stays PENDING and is retried on the next run.
 * This gives at-least-once delivery; Billing Service handles duplicates.</p>
 */
@Component
public class ChargingSessionCompletedPublisher {

    private static final Logger log = LoggerFactory.getLogger(ChargingSessionCompletedPublisher.class);

    private final OutboxEventRepository outboxEventRepository;
    private final RabbitTemplate rabbitTemplate;
    private final ChargingMessagingProperties properties;
    private final Clock clock;

    public ChargingSessionCompletedPublisher(OutboxEventRepository outboxEventRepository,
                                             RabbitTemplate rabbitTemplate,
                                             ChargingMessagingProperties properties,
                                             Clock clock) {
        this.outboxEventRepository = outboxEventRepository;
        this.rabbitTemplate = rabbitTemplate;
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * Publishes the oldest pending events.
     *
     * @return number of events confirmed and marked SENT in this run
     */
    public int publishPending() {
        List<OutboxEvent> pending = outboxEventRepository.findByStatusOrderByIdAsc(
                OutboxEventStatus.PENDING, Limit.of(properties.batchSize()));
        int sent = 0;
        for (OutboxEvent event : pending) {
            if (publish(event)) {
                sent++;
            }
            else {
                // Keep order and avoid hammering a broker that is down: try the rest on the next run.
                break;
            }
        }
        return sent;
    }

    private boolean publish(OutboxEvent event) {
        String failure;
        try {
            CorrelationData correlation = new CorrelationData(event.getEventId().toString());
            rabbitTemplate.send(properties.exchange(), properties.routingKey(), toMessage(event), correlation);
            CorrelationData.Confirm confirm = correlation.getFuture()
                    .get(properties.confirmTimeout().toMillis(), TimeUnit.MILLISECONDS);
            ReturnedMessage returned = correlation.getReturned();
            if (!confirm.isAck()) {
                failure = "Broker did not confirm the message (nack): " + confirm.getReason();
            }
            else if (returned != null) {
                failure = "Message was not routed to any queue: " + returned.getReplyText();
            }
            else {
                event.markSent(clock.instant());
                outboxEventRepository.save(event);
                log.info("Published {} event {} for session {}", event.getEventType(), event.getEventId(),
                        event.getSessionId());
                return true;
            }
        }
        catch (AmqpException ex) {
            failure = "Broker unavailable: " + ex.getMessage();
        }
        catch (TimeoutException ex) {
            failure = "No publisher confirm within " + properties.confirmTimeout().toMillis() + " ms";
        }
        catch (ExecutionException ex) {
            failure = "Publishing failed: " + ex.getCause();
        }
        catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            failure = "Publishing interrupted";
        }
        event.recordFailure(failure);
        outboxEventRepository.save(event);
        log.warn("Event {} for session {} stays PENDING (attempt {}): {}", event.getEventId(),
                event.getSessionId(), event.getAttempts(), failure);
        return false;
    }

    private Message toMessage(OutboxEvent event) {
        return MessageBuilder.withBody(event.getPayload().getBytes(StandardCharsets.UTF_8))
                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                .setContentEncoding(StandardCharsets.UTF_8.name())
                .setMessageId(event.getEventId().toString())
                .setType(event.getEventType())
                .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                .build();
    }
}
