package edu.yeditepe.comp301.evcharging.charging.session;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import edu.yeditepe.comp301.evcharging.charging.error.ConflictException;
import edu.yeditepe.comp301.evcharging.charging.error.DownstreamServiceException;
import edu.yeditepe.comp301.evcharging.charging.error.ResourceAccessDeniedException;
import edu.yeditepe.comp301.evcharging.charging.error.ResourceNotFoundException;
import edu.yeditepe.comp301.evcharging.charging.messaging.OutboxEvent;
import edu.yeditepe.comp301.evcharging.charging.messaging.OutboxEventRepository;
import edu.yeditepe.comp301.evcharging.charging.reservation.Reservation;
import edu.yeditepe.comp301.evcharging.charging.reservation.ReservationClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.dao.DataIntegrityViolationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChargingSessionServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-05T12:30:00Z");
    private static final String USER = "demo-user-1";
    private static final String TOKEN = "jwt-token";

    @Mock
    private ChargingSessionRepository sessionRepository;
    @Mock
    private OutboxEventRepository outboxEventRepository;
    @Mock
    private ReservationClient reservationClient;

    private ChargingSessionService service;

    @BeforeEach
    void setUp() {
        service = new ChargingSessionService(sessionRepository, outboxEventRepository, reservationClient,
                new ReservationEligibilityValidator(), new ChargingSimulationProperties(new BigDecimal("720")),
                JsonMapper.builder().build(), Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private static Reservation validReservation() {
        return new Reservation(42, USER, 7, true, "CONFIRMED", NOW.minusSeconds(1800), NOW.plusSeconds(1800),
                new BigDecimal("8.00"), "TRY");
    }

    private static ChargingSession activeSession(String owner) {
        return ChargingSession.start(42L, owner, 7L, new BigDecimal("720"), new BigDecimal("8.00"), "TRY", NOW);
    }

    @Test
    void startCopiesLockedPriceAndCurrencyFromReservation() {
        when(sessionRepository.findByReservationId(42L)).thenReturn(Optional.empty());
        when(reservationClient.getReservation(42L, TOKEN)).thenReturn(validReservation());
        when(sessionRepository.saveAndFlush(any(ChargingSession.class))).thenAnswer(inv -> inv.getArgument(0));

        StartChargingResult result = service.start(42L, USER, TOKEN);

        assertThat(result.created()).isTrue();
        ChargingSession session = result.session();
        assertThat(session.getStatus()).isEqualTo(ChargingSessionStatus.ACTIVE);
        assertThat(session.getUserId()).isEqualTo(USER);
        assertThat(session.getChargingPointId()).isEqualTo(7L);
        assertThat(session.getPricePerKwh()).isEqualByComparingTo("8.00");
        assertThat(session.getCurrency()).isEqualTo("TRY");
        assertThat(session.getStartedAt()).isEqualTo(NOW);
    }

    @Test
    void repeatedStartReturnsActiveSessionWithoutCallingReservationService() {
        ChargingSession active = activeSession(USER);
        when(sessionRepository.findByReservationId(42L)).thenReturn(Optional.of(active));

        StartChargingResult result = service.start(42L, USER, TOKEN);

        assertThat(result.created()).isFalse();
        assertThat(result.session()).isSameAs(active);
        verifyNoInteractions(reservationClient);
    }

    @Test
    void startAfterCompletionIsAConflict() {
        ChargingSession completed = activeSession(USER);
        completed.complete(NOW.plusSeconds(60));
        when(sessionRepository.findByReservationId(42L)).thenReturn(Optional.of(completed));

        assertThatThrownBy(() -> service.start(42L, USER, TOKEN)).isInstanceOf(ConflictException.class);
    }

    @Test
    void startOnReservationWithAnotherUsersSessionIsForbidden() {
        when(sessionRepository.findByReservationId(42L)).thenReturn(Optional.of(activeSession("demo-user-2")));

        assertThatThrownBy(() -> service.start(42L, USER, TOKEN)).isInstanceOf(ResourceAccessDeniedException.class);
    }

    @Test
    void nothingIsSavedWhenReservationServiceFails() {
        when(sessionRepository.findByReservationId(42L)).thenReturn(Optional.empty());
        when(reservationClient.getReservation(42L, TOKEN))
                .thenThrow(DownstreamServiceException.unavailable("Reservation Service is unavailable."));

        assertThatThrownBy(() -> service.start(42L, USER, TOKEN)).isInstanceOf(DownstreamServiceException.class);
        verify(sessionRepository, never()).saveAndFlush(any());
    }

    @Test
    void concurrentStartThatLosesTheInsertRaceReturnsTheWinningSession() {
        ChargingSession winner = activeSession(USER);
        when(sessionRepository.findByReservationId(42L)).thenReturn(Optional.empty(), Optional.of(winner));
        when(reservationClient.getReservation(42L, TOKEN)).thenReturn(validReservation());
        when(sessionRepository.saveAndFlush(any(ChargingSession.class)))
                .thenThrow(new DataIntegrityViolationException("uk_charging_sessions_reservation"));

        StartChargingResult result = service.start(42L, USER, TOKEN);

        assertThat(result.created()).isFalse();
        assertThat(result.session()).isSameAs(winner);
    }

    @Test
    void stopCompletesSessionAndStoresOneOutboxEvent() {
        ChargingSession active = activeSession(USER);
        when(sessionRepository.findByIdForUpdate(15L)).thenReturn(Optional.of(active));
        service = serviceAt(NOW.plusSeconds(60));

        ChargingSession stopped = service.stop(15L, USER);

        assertThat(stopped.getStatus()).isEqualTo(ChargingSessionStatus.COMPLETED);
        assertThat(stopped.getDurationSeconds()).isEqualTo(60);
        assertThat(stopped.getEnergyKwh()).isEqualByComparingTo("12.000");
        ArgumentCaptor<OutboxEvent> captor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxEventRepository).save(captor.capture());
        String payload = captor.getValue().getPayload();
        assertThat(payload).contains("\"reservationId\":42", "\"userId\":\"demo-user-1\"", "\"energyKwh\":12.000",
                "\"pricePerKwh\":8.00", "\"currency\":\"TRY\"", "\"completedAt\":\"2026-12-05T12:31:00Z\"");
        assertThat(payload).doesNotContain("token", "secret", "password");
    }

    @Test
    void repeatedStopKeepsOriginalResultAndStoresNoSecondEvent() {
        ChargingSession completed = activeSession(USER);
        completed.complete(NOW.plusSeconds(60));
        when(sessionRepository.findByIdForUpdate(15L)).thenReturn(Optional.of(completed));
        service = serviceAt(NOW.plusSeconds(3600));

        ChargingSession result = service.stop(15L, USER);

        assertThat(result.getEndedAt()).isEqualTo(NOW.plusSeconds(60));
        assertThat(result.getEnergyKwh()).isEqualByComparingTo("12.000");
        verify(outboxEventRepository, never()).save(any());
    }

    @Test
    void stopOfAnotherUsersSessionIsForbidden() {
        when(sessionRepository.findByIdForUpdate(15L)).thenReturn(Optional.of(activeSession("demo-user-2")));

        assertThatThrownBy(() -> service.stop(15L, USER)).isInstanceOf(ResourceAccessDeniedException.class);
        verify(outboxEventRepository, never()).save(any());
    }

    @Test
    void stopOfUnknownSessionIsNotFound() {
        when(sessionRepository.findByIdForUpdate(eq(99L))).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.stop(99L, USER)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void readingAnotherUsersSessionIsForbidden() {
        when(sessionRepository.findById(15L)).thenReturn(Optional.of(activeSession("demo-user-2")));

        assertThatThrownBy(() -> service.getSession(15L, USER)).isInstanceOf(ResourceAccessDeniedException.class);
        verify(reservationClient, never()).getReservation(anyLong(), anyString());
    }

    private ChargingSessionService serviceAt(Instant now) {
        return new ChargingSessionService(sessionRepository, outboxEventRepository, reservationClient,
                new ReservationEligibilityValidator(), new ChargingSimulationProperties(new BigDecimal("720")),
                JsonMapper.builder().build(), Clock.fixed(now, ZoneOffset.UTC));
    }
}
