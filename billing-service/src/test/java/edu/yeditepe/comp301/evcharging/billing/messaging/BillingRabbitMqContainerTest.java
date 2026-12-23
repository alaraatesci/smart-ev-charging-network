package edu.yeditepe.comp301.evcharging.billing.messaging;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;

import edu.yeditepe.comp301.evcharging.billing.bill.Bill;
import edu.yeditepe.comp301.evcharging.billing.bill.BillRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.rabbitmq.RabbitMQContainer;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Real broker: exchange -> queue -> listener -> database, duplicates and the dead-letter queue.
 * Skipped automatically when Docker is not available.
 */
@SpringBootTest(properties = {
        "spring.rabbitmq.listener.simple.auto-startup=true",
        "spring.rabbitmq.listener.simple.retry.initial-interval=100ms"
})
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
class BillingRabbitMqContainerTest {

    @Container
    @ServiceConnection
    static RabbitMQContainer rabbitMq = new RabbitMQContainer("rabbitmq:4-management");

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Autowired
    private BillRepository billRepository;

    @Autowired
    private BillingMessagingProperties properties;

    @BeforeEach
    void clean() {
        billRepository.deleteAll();
        while (rabbitTemplate.receive(properties.deadLetterQueue()) != null) {
            // drain messages left by other tests
        }
    }

    private void publish(String json) {
        Message message = MessageBuilder.withBody(json.getBytes(StandardCharsets.UTF_8))
                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                .build();
        rabbitTemplate.send(properties.exchange(), properties.routingKey(), message);
    }

    private static String eventJson(UUID eventId, long sessionId, String price) {
        return """
                {"eventId":"%s","sessionId":%d,"reservationId":42,"userId":"demo-user-1","completedAt":"2026-12-05T12:31:00Z",\
                "energyKwh":12.000,"pricePerKwh":%s,"currency":"TRY"}""".formatted(eventId, sessionId, price);
    }

    @Test
    void eventFromBrokerCreatesBillAndDuplicateIsIgnored() {
        UUID eventId = UUID.randomUUID();
        publish(eventJson(eventId, 15, "8.0000"));
        publish(eventJson(eventId, 15, "8.0000")); // duplicate delivery

        await().atMost(Duration.ofSeconds(10)).until(() -> billRepository.findBySessionId(15L).isPresent());
        Bill bill = billRepository.findBySessionId(15L).orElseThrow();
        assertThat(bill.getAmount()).isEqualByComparingTo("96.00");

        await().during(Duration.ofSeconds(1)).atMost(Duration.ofSeconds(3))
                .until(() -> billRepository.countBySessionId(15L) == 1);
        assertThat(rabbitTemplate.receive(properties.deadLetterQueue(), 500)).isNull();
    }

    @Test
    void invalidEventGoesToDeadLetterQueue() {
        publish(eventJson(UUID.randomUUID(), 16, "-1"));

        Message dead = rabbitTemplate.receive(properties.deadLetterQueue(), 10_000);
        assertThat(dead).isNotNull();
        assertThat(billRepository.count()).isZero();
    }

    @Test
    void unreadableJsonGoesToDeadLetterQueue() {
        publish("{not json");

        Message dead = rabbitTemplate.receive(properties.deadLetterQueue(), 10_000);
        assertThat(dead).isNotNull();
        assertThat(new String(dead.getBody(), StandardCharsets.UTF_8)).isEqualTo("{not json");
    }
}
