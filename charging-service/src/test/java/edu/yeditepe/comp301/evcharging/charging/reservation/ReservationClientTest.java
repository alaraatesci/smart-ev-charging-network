package edu.yeditepe.comp301.evcharging.charging.reservation;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import edu.yeditepe.comp301.evcharging.charging.error.ApiException;
import edu.yeditepe.comp301.evcharging.charging.error.DownstreamServiceException;
import edu.yeditepe.comp301.evcharging.charging.error.ResourceAccessDeniedException;
import edu.yeditepe.comp301.evcharging.charging.error.ResourceNotFoundException;
import edu.yeditepe.comp301.evcharging.charging.support.ReservationServiceStub;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Talks to a real local HTTP stub, so timeouts and retries are tested for real. */
class ReservationClientTest {

    private static final Instant START = Instant.parse("2026-12-05T12:00:00Z");
    private static final Instant END = Instant.parse("2026-12-05T13:00:00Z");

    private final ReservationServiceStub stub = ReservationServiceStub.instance();
    private ReservationClient client;

    @BeforeEach
    void setUp() {
        stub.reset();
        client = new ReservationClient(RestClient.builder(), new ReservationClientProperties(stub.baseUrl(),
                Duration.ofMillis(500), Duration.ofMillis(800), 3, Duration.ofMillis(20), List.of("CONFIRMED")));
    }

    @Test
    void mapsReservationAndForwardsBearerToken() {
        stub.willReturnReservation(42, "demo-user-1", "CONFIRMED", START, END, "8.00", "TRY");

        Reservation reservation = client.getReservation(42, "token-123");

        assertThat(reservation.id()).isEqualTo(42);
        assertThat(reservation.userId()).isEqualTo("demo-user-1");
        assertThat(reservation.chargingPointId()).isEqualTo(7);
        assertThat(reservation.approved()).isTrue();
        assertThat(reservation.startTime()).isEqualTo(START);
        assertThat(reservation.pricePerKwh()).isEqualByComparingTo("8.00");
        assertThat(reservation.currency()).isEqualTo("TRY");
        assertThat(stub.lastAuthorizationHeader()).isEqualTo("Bearer token-123");
    }

    @Test
    void statusOutsideApprovedListIsNotApproved() {
        stub.willReturnReservation(43, "demo-user-1", "CANCELLED", START, END, "8.00", "TRY");

        assertThat(client.getReservation(43, "t").approved()).isFalse();
    }

    @Test
    void notFoundIsTranslatedWithoutRetry() {
        assertThatThrownBy(() -> client.getReservation(404, "t")).isInstanceOf(ResourceNotFoundException.class);
        assertThat(stub.hits(404)).isEqualTo(1);
    }

    @Test
    void forbiddenIsTranslatedWithoutRetry() {
        stub.willReturn(44, 403, "{}", 0);

        assertThatThrownBy(() -> client.getReservation(44, "t")).isInstanceOf(ResourceAccessDeniedException.class);
        assertThat(stub.hits(44)).isEqualTo(1);
    }

    @Test
    void serviceUnavailableIsRetriedAtMostThreeTimes() {
        stub.willReturn(45, 503, "{}", 0);

        assertThatThrownBy(() -> client.getReservation(45, "t"))
                .isInstanceOf(DownstreamServiceException.class)
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(stub.hits(45)).isEqualTo(3);
    }

    @Test
    void internalServerErrorIsNotRetried() {
        stub.willReturn(46, 500, "{}", 0);

        assertThatThrownBy(() -> client.getReservation(46, "t")).isInstanceOf(DownstreamServiceException.class);
        assertThat(stub.hits(46)).isEqualTo(1);
    }

    @Test
    void slowResponseTimesOutQuicklyWithoutRetry() {
        stub.willReturnReservation(47, "demo-user-1", "CONFIRMED", START, END, "8.00", "TRY", 2_000);

        long started = System.nanoTime();
        assertThatThrownBy(() -> client.getReservation(47, "t"))
                .isInstanceOf(DownstreamServiceException.class)
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.GATEWAY_TIMEOUT);
        assertThat(Duration.ofNanos(System.nanoTime() - started)).isLessThan(Duration.ofMillis(1_800));
        assertThat(stub.hits(47)).isEqualTo(1);
    }

    @Test
    void connectionRefusedIsRetriedThenReportedAsUnavailable() {
        ReservationClient offline = new ReservationClient(RestClient.builder(), new ReservationClientProperties(
                "http://localhost:1", Duration.ofMillis(300), Duration.ofMillis(300), 3, Duration.ofMillis(10),
                List.of("CONFIRMED")));

        assertThatThrownBy(() -> offline.getReservation(42, "t"))
                .isInstanceOf(DownstreamServiceException.class)
                .extracting(ex -> ((ApiException) ex).getErrorCode())
                .isEqualTo("RESERVATION_SERVICE_UNAVAILABLE");
    }

    @Test
    void incompleteDataIsABadGatewayError() {
        stub.willReturn(48, 200, "{\"id\":48,\"status\":\"CONFIRMED\"}", 0);

        assertThatThrownBy(() -> client.getReservation(48, "t"))
                .isInstanceOf(DownstreamServiceException.class)
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.BAD_GATEWAY);
    }
}
