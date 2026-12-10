package edu.yeditepe.comp301.evcharging.charging.messaging;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.ReturnedMessage;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.data.domain.Limit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChargingSessionCompletedPublisherTest {

    private static final Instant NOW = Instant.parse("2026-12-05T12:31:00Z");

    @Mock
    private OutboxEventRepository repository;
    @Mock
    private RabbitTemplate rabbitTemplate;

    private ChargingSessionCompletedPublisher publisher;
    private OutboxEvent event;

    @BeforeEach
    void setUp() {
        publisher = new ChargingSessionCompletedPublisher(repository, rabbitTemplate,
                new ChargingMessagingProperties("ev.charging.events", "charging.session.completed",
                        Duration.ofMillis(200), 50),
                Clock.fixed(NOW, ZoneOffset.UTC));
        event = OutboxEvent.pending(UUID.randomUUID(), "ChargingSessionCompleted", 15L,
                "{\"sessionId\":15}", NOW);
        when(repository.findByStatusOrderByIdAsc(eq(OutboxEventStatus.PENDING), any(Limit.class)))
                .thenReturn(List.of(event));
    }

    @Test
    void marksEventSentAfterBrokerConfirmsAndRoutes() {
        doAnswer(invocation -> {
            CorrelationData correlation = invocation.getArgument(3);
            correlation.getFuture().complete(new CorrelationData.Confirm(true, null));
            return null;
        }).when(rabbitTemplate).send(eq("ev.charging.events"), eq("charging.session.completed"), any(Message.class),
                any(CorrelationData.class));

        assertThat(publisher.publishPending()).isEqualTo(1);

        assertThat(event.getStatus()).isEqualTo(OutboxEventStatus.SENT);
        assertThat(event.getSentAt()).isEqualTo(NOW);
        ArgumentCaptor<Message> message = ArgumentCaptor.forClass(Message.class);
        verify(rabbitTemplate).send(any(), any(), message.capture(), any(CorrelationData.class));
        assertThat(message.getValue().getMessageProperties().getContentType()).isEqualTo("application/json");
        assertThat(message.getValue().getMessageProperties().getMessageId()).isEqualTo(event.getEventId().toString());
        verify(repository).save(event);
    }

    @Test
    void keepsEventPendingWhenBrokerIsDown() {
        doThrow(new AmqpConnectException(new java.net.ConnectException("Connection refused")))
                .when(rabbitTemplate).send(any(), any(), any(Message.class), any(CorrelationData.class));

        assertThat(publisher.publishPending()).isZero();

        assertThat(event.getStatus()).isEqualTo(OutboxEventStatus.PENDING);
        assertThat(event.getAttempts()).isEqualTo(1);
        assertThat(event.getLastError()).startsWith("Broker unavailable");
        verify(repository).save(event);
    }

    @Test
    void keepsEventPendingWhenMessageIsUnroutable() {
        doAnswer(invocation -> {
            Message message = invocation.getArgument(2);
            CorrelationData correlation = invocation.getArgument(3);
            correlation.setReturned(new ReturnedMessage(message, 312, "NO_ROUTE", "ev.charging.events",
                    "charging.session.completed"));
            correlation.getFuture().complete(new CorrelationData.Confirm(true, null));
            return null;
        }).when(rabbitTemplate).send(any(), any(), any(Message.class), any(CorrelationData.class));

        assertThat(publisher.publishPending()).isZero();

        assertThat(event.getStatus()).isEqualTo(OutboxEventStatus.PENDING);
        assertThat(event.getLastError()).contains("NO_ROUTE");
    }

    @Test
    void keepsEventPendingWhenBrokerNacks() {
        doAnswer(invocation -> {
            CorrelationData correlation = invocation.getArgument(3);
            correlation.getFuture().complete(new CorrelationData.Confirm(false, "internal error"));
            return null;
        }).when(rabbitTemplate).send(any(), any(), any(Message.class), any(CorrelationData.class));

        assertThat(publisher.publishPending()).isZero();

        assertThat(event.getStatus()).isEqualTo(OutboxEventStatus.PENDING);
        assertThat(event.getLastError()).contains("nack");
    }

    @Test
    void keepsEventPendingWhenNoConfirmArrives() {
        // send() succeeds but the confirm future is never completed -> timeout after 200 ms
        assertThat(publisher.publishPending()).isZero();

        assertThat(event.getStatus()).isEqualTo(OutboxEventStatus.PENDING);
        assertThat(event.getLastError()).contains("No publisher confirm");
        verify(repository, never()).delete(any());
    }
}
