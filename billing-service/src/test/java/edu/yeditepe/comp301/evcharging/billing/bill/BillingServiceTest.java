package edu.yeditepe.comp301.evcharging.billing.bill;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import edu.yeditepe.comp301.evcharging.billing.error.ResourceAccessDeniedException;
import edu.yeditepe.comp301.evcharging.billing.error.ResourceNotFoundException;
import edu.yeditepe.comp301.evcharging.billing.messaging.ChargingSessionCompletedEvent;
import edu.yeditepe.comp301.evcharging.billing.support.TestEvents;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BillingServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-05T12:31:02Z");

    @Mock
    private BillRepository billRepository;

    private BillingService service;

    @BeforeEach
    void setUp() {
        service = new BillingService(billRepository, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void createsSimulatedPaidBillFromLockedEventPrice() {
        ChargingSessionCompletedEvent event = TestEvents.completed(15, "demo-user-1");
        when(billRepository.findBySessionId(15L)).thenReturn(Optional.empty());
        when(billRepository.saveAndFlush(any(Bill.class))).thenAnswer(invocation -> invocation.getArgument(0));

        BillCreationResult result = service.createBill(event);

        assertThat(result.created()).isTrue();
        Bill bill = result.bill();
        assertThat(bill.getAmount()).isEqualTo("96.00");
        assertThat(bill.getCurrency()).isEqualTo("TRY");
        assertThat(bill.getPaymentStatus()).isEqualTo(PaymentStatus.SIMULATED_PAID);
        assertThat(bill.getSessionId()).isEqualTo(15L);
        assertThat(bill.getEventId()).isEqualTo(event.eventId());
        assertThat(bill.getSessionCompletedAt()).isEqualTo(TestEvents.COMPLETED_AT);
        assertThat(bill.getCreatedAt()).isEqualTo(NOW);
    }

    @Test
    void duplicateEventReturnsExistingBillWithoutSaving() {
        Bill existing = Bill.create(15L, java.util.UUID.randomUUID(), "demo-user-1", new java.math.BigDecimal("12.000"),
                new java.math.BigDecimal("8.0000"), "TRY", TestEvents.COMPLETED_AT, NOW);
        when(billRepository.findBySessionId(15L)).thenReturn(Optional.of(existing));

        BillCreationResult result = service.createBill(TestEvents.completed(15, "demo-user-1"));

        assertThat(result.created()).isFalse();
        assertThat(result.bill()).isSameAs(existing);
        verify(billRepository, never()).saveAndFlush(any());
    }

    @Test
    void anotherUsersBillIsForbidden() {
        Bill bill = Bill.create(15L, java.util.UUID.randomUUID(), "demo-user-2", new java.math.BigDecimal("1.000"),
                new java.math.BigDecimal("8.0000"), "TRY", TestEvents.COMPLETED_AT, NOW);
        when(billRepository.findById(3L)).thenReturn(Optional.of(bill));

        assertThatThrownBy(() -> service.getBill(3L, "demo-user-1")).isInstanceOf(ResourceAccessDeniedException.class);
    }

    @Test
    void unknownBillIsNotFound() {
        when(billRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getBill(99L, "demo-user-1")).isInstanceOf(ResourceNotFoundException.class);
    }
}
