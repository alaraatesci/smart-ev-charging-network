package reservation_service;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.rabbitmq.RabbitMQContainer;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/** Real broker: exchange -> queue -> listener -> database, and the dead-letter queue. Skipped without Docker. */
@SpringBootTest(properties = "spring.rabbitmq.listener.simple.auto-startup=true")
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
class ReservationRabbitMqContainerTest {

    @Container
    @ServiceConnection
    static RabbitMQContainer rabbitMq = new RabbitMQContainer("rabbitmq:4-management");

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Autowired
    private ReservationRepository repository;

    @Test
    void eventFromBrokerCompletesTheReservation() {
        Reservation reservation = new Reservation();
        reservation.setStatus(ReservationStatus.ACTIVE);
        Long id = repository.save(reservation).getId();

        publish(String.valueOf(id));

        await().atMost(Duration.ofSeconds(10)).until(
                () -> repository.findById(id).orElseThrow().getStatus() == ReservationStatus.COMPLETED);
    }

    @Test
    void eventWithoutReservationGoesToTheDeadLetterQueue() {
        publish("null");

        assertThat(rabbitTemplate.receive(RabbitMqConfig.DEAD_LETTER_QUEUE, 10_000)).isNotNull();
    }

    private void publish(String reservationId) {
        String json = """
                {"eventId":"%s","sessionId":15,"reservationId":%s,"userId":"5","completedAt":"2026-12-05T12:31:00Z",\
                "energyKwh":12.000,"pricePerKwh":8.0000,"currency":"TRY"}""".formatted(UUID.randomUUID(), reservationId);
        Message message = MessageBuilder.withBody(json.getBytes(StandardCharsets.UTF_8))
                .setContentType(MessageProperties.CONTENT_TYPE_JSON).build();
        rabbitTemplate.send(RabbitMqConfig.EXCHANGE, RabbitMqConfig.ROUTING_KEY, message);
    }
}
