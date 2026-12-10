package edu.yeditepe.comp301.evcharging.charging.messaging;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;

import edu.yeditepe.comp301.evcharging.charging.session.ChargingSession;
import edu.yeditepe.comp301.evcharging.charging.session.ChargingSessionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.rabbitmq.RabbitMQContainer;

import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Publishes through a real RabbitMQ broker. Skipped automatically when Docker is not available.
 * Shows that an unroutable event stays PENDING and is delivered once a queue is bound.
 */
@SpringBootTest(properties = "reservation-service.base-url=http://localhost:1")
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
class OutboxPublisherRabbitMqContainerTest {

    private static final String TEST_QUEUE = "test.charging-session-completed";

    @Container
    @ServiceConnection
    static RabbitMQContainer rabbitMq = new RabbitMQContainer("rabbitmq:4-management");

    @Autowired
    private ChargingSessionCompletedPublisher publisher;
    @Autowired
    private OutboxEventRepository outboxEventRepository;
    @Autowired
    private ChargingSessionRepository sessionRepository;
    @Autowired
    private AmqpAdmin amqpAdmin;
    @Autowired
    private RabbitTemplate rabbitTemplate;
    @Autowired
    private TopicExchange chargingEventsExchange;

    @BeforeEach
    void clean() {
        outboxEventRepository.deleteAll();
        sessionRepository.deleteAll();
        amqpAdmin.deleteQueue(TEST_QUEUE);
    }

    @Test
    void eventStaysPendingUntilItCanBeRoutedThenIsDeliveredOnce() {
        ChargingSession session = sessionRepository.saveAndFlush(ChargingSession.start(42L, "demo-user-1", 7L,
                new BigDecimal("720"), new BigDecimal("8.00"), "TRY", Instant.parse("2026-12-05T12:30:00Z")));
        UUID eventId = UUID.randomUUID();
        outboxEventRepository.saveAndFlush(OutboxEvent.pending(eventId, "ChargingSessionCompleted", session.getId(),
                "{\"eventId\":\"" + eventId + "\",\"sessionId\":" + session.getId() + "}", Instant.now()));

        // 1) No queue is bound yet (Billing not running): broker returns the message, event stays PENDING.
        assertThat(publisher.publishPending()).isZero();
        OutboxEvent pending = outboxEventRepository.findAll().getFirst();
        assertThat(pending.getStatus()).isEqualTo(OutboxEventStatus.PENDING);
        assertThat(pending.getLastError()).contains("NO_ROUTE");

        // 2) Billing's queue exists now: the retry succeeds and the event is marked SENT.
        // Durable: RabbitMQ 4 rejects non-durable, non-exclusive queues (deprecated feature transient_nonexcl_queues).
        Queue queue = new Queue(TEST_QUEUE, true, false, false);
        amqpAdmin.declareQueue(queue);
        Binding binding = BindingBuilder.bind(queue).to(chargingEventsExchange).with("charging.session.completed");
        amqpAdmin.declareBinding(binding);

        assertThat(publisher.publishPending()).isEqualTo(1);
        assertThat(outboxEventRepository.findAll().getFirst().getStatus()).isEqualTo(OutboxEventStatus.SENT);

        Message received = rabbitTemplate.receive(TEST_QUEUE, 5_000);
        assertThat(received).isNotNull();
        assertThat(received.getMessageProperties().getMessageId()).isEqualTo(eventId.toString());
        assertThat(new String(received.getBody(), StandardCharsets.UTF_8)).contains(eventId.toString());

        // 3) Nothing left to publish: no duplicate is sent.
        assertThat(publisher.publishPending()).isZero();
    }
}
