package reservation_service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReservationServiceTest {

    @Mock
    private ReservationRepository reservationRepository;

    @Mock
    private StationClient stationClient;

    @Mock
    private ChargingClient chargingClient;

    @InjectMocks
    private ReservationService reservationService;

    @Test
    void snapshotsStationTariffAndActivatesReservation() {
        Reservation request = request(2L, Instant.now().plus(Duration.ofHours(1)), Duration.ofHours(1));
        when(stationClient.getChargingPoint(2L)).thenReturn(point("AVAILABLE", "11.90", "TRY"));
        when(reservationRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Reservation saved = reservationService.createReservation(request);

        assertThat(saved.getStatus()).isEqualTo(ReservationStatus.ACTIVE);
        assertThat(saved.getPricePerKwh()).isEqualByComparingTo("11.90");
        assertThat(saved.getCurrency()).isEqualTo("TRY");
    }

    @Test
    void rejectsOverlappingActiveReservationWith409() {
        Instant start = Instant.now().plus(Duration.ofHours(1));
        Reservation request = request(2L, start, Duration.ofHours(1));
        when(stationClient.getChargingPoint(2L)).thenReturn(point("AVAILABLE", "11.90", "TRY"));
        when(reservationRepository.existsByChargingPointIdAndStartTimeLessThanAndEndTimeGreaterThanAndStatus(
                eq(2L), eq(start.plus(Duration.ofHours(1))), eq(start), eq(ReservationStatus.ACTIVE))).thenReturn(true);

        assertStatus(() -> reservationService.createReservation(request), HttpStatus.CONFLICT);
        verify(reservationRepository, never()).save(any());
    }

    @Test
    void rejectsOutOfOrderPointWith409() {
        when(stationClient.getChargingPoint(3L)).thenReturn(point("OUT_OF_ORDER", "9.80", "TRY"));
        assertStatus(() -> reservationService.createReservation(
                request(3L, Instant.now().plus(Duration.ofHours(1)), Duration.ofHours(1))), HttpStatus.CONFLICT);
    }

    @Test
    void mapsStationErrors() {
        when(stationClient.getChargingPoint(999L)).thenThrow(HttpClientErrorException.create(
                HttpStatus.NOT_FOUND, "Not Found", null, null, null));
        assertStatus(() -> reservationService.createReservation(
                request(999L, Instant.now().plus(Duration.ofHours(1)), Duration.ofHours(1))), HttpStatus.NOT_FOUND);

        when(stationClient.getChargingPoint(2L)).thenThrow(new ResourceAccessException("Connection refused"));
        assertStatus(() -> reservationService.createReservation(
                request(2L, Instant.now().plus(Duration.ofHours(1)), Duration.ofHours(1))), HttpStatus.SERVICE_UNAVAILABLE);
    }

    @Test
    void validatesTimeWindow() {
        assertStatus(() -> reservationService.createReservation(
                request(2L, Instant.now().plus(Duration.ofHours(2)), Duration.ofHours(-1))), HttpStatus.BAD_REQUEST);
        assertStatus(() -> reservationService.createReservation(
                request(2L, Instant.now().minus(Duration.ofHours(1)), Duration.ofHours(2))), HttpStatus.BAD_REQUEST);
    }

    @Test
    void onlyOwnerCanReadOrCancel() {
        Reservation existing = request(2L, Instant.now(), Duration.ofHours(1));
        existing.setUserId(7L);
        when(reservationRepository.findById(10L)).thenReturn(Optional.of(existing));

        assertStatus(() -> reservationService.getReservationForUser(10L, 8L), HttpStatus.FORBIDDEN);
        assertThat(reservationService.getReservationForUser(10L, 7L)).isSameAs(existing);
        assertStatus(() -> reservationService.getReservationForUser(11L, 7L), HttpStatus.NOT_FOUND);
    }

    @Test
    void cancelsOnlyWhenChargingNeverStarted() {
        Reservation existing = existing(ReservationStatus.ACTIVE);
        when(chargingClient.hasSession(10L, "Bearer t")).thenReturn(false);
        when(reservationRepository.changeStatus(10L, ReservationStatus.ACTIVE, ReservationStatus.CANCELLED))
                .thenAnswer(invocation -> {
                    existing.setStatus(ReservationStatus.CANCELLED);
                    return 1;
                });

        assertThat(reservationService.cancelReservation(10L, 7L, "Bearer t").getStatus())
                .isEqualTo(ReservationStatus.CANCELLED);
    }

    @Test
    void rejectsCancelWith409WhenASessionExists() {
        existing(ReservationStatus.ACTIVE);
        when(chargingClient.hasSession(10L, "Bearer t")).thenReturn(true);

        assertStatus(() -> reservationService.cancelReservation(10L, 7L, "Bearer t"), HttpStatus.CONFLICT);
        verify(reservationRepository, never()).changeStatus(any(), any(), any());
    }

    @Test
    void doesNotCancelWhenChargingServiceIsUnreachable() {
        existing(ReservationStatus.ACTIVE);
        when(chargingClient.hasSession(10L, "Bearer t")).thenThrow(new ResourceAccessException("Connection refused"));

        assertStatus(() -> reservationService.cancelReservation(10L, 7L, "Bearer t"), HttpStatus.SERVICE_UNAVAILABLE);
        verify(reservationRepository, never()).changeStatus(any(), any(), any());
    }

    @Test
    void repeatedCancelIsAcceptedAndCompletedReservationCannotBeCancelled() {
        existing(ReservationStatus.CANCELLED);
        assertThat(reservationService.cancelReservation(10L, 7L, "Bearer t").getStatus())
                .isEqualTo(ReservationStatus.CANCELLED);

        existing(ReservationStatus.COMPLETED);
        assertStatus(() -> reservationService.cancelReservation(10L, 7L, "Bearer t"), HttpStatus.CONFLICT);
        verify(chargingClient, never()).hasSession(any(), any());
    }

    @Test
    void rejectsCancelWith409WhenTheReservationIsCompletedMeanwhile() {
        existing(ReservationStatus.ACTIVE);
        when(chargingClient.hasSession(10L, "Bearer t")).thenReturn(false);
        when(reservationRepository.changeStatus(10L, ReservationStatus.ACTIVE, ReservationStatus.CANCELLED))
                .thenAnswer(invocation -> {
                    existing(ReservationStatus.COMPLETED);
                    return 0;
                });

        assertStatus(() -> reservationService.cancelReservation(10L, 7L, "Bearer t"), HttpStatus.CONFLICT);
    }

    private Reservation existing(ReservationStatus status) {
        Reservation existing = request(2L, Instant.now(), Duration.ofHours(1));
        existing.setStatus(status);
        when(reservationRepository.findById(10L)).thenReturn(Optional.of(existing));
        return existing;
    }

    private static void assertStatus(Runnable action, HttpStatus status) {
        assertThatThrownBy(action::run)
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        ex -> assertThat(ex.getStatusCode()).isEqualTo(status));
    }

    private static Reservation request(Long pointId, Instant start, Duration length) {
        Reservation reservation = new Reservation();
        reservation.setChargingPointId(pointId);
        reservation.setStartTime(start);
        reservation.setEndTime(start.plus(length));
        reservation.setUserId(7L);
        return reservation;
    }

    private static ChargingPointResponse point(String status, String price, String currency) {
        ChargingPointResponse point = new ChargingPointResponse();
        ReflectionTestUtils.setField(point, "status", status);
        ReflectionTestUtils.setField(point, "pricePerKwh", new BigDecimal(price));
        ReflectionTestUtils.setField(point, "currency", currency);
        return point;
    }
}
