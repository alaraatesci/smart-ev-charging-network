package edu.yeditepe.comp301.evcharging.charging.reservation;

import java.net.SocketTimeoutException;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import edu.yeditepe.comp301.evcharging.charging.error.DownstreamServiceException;
import edu.yeditepe.comp301.evcharging.charging.error.ResourceAccessDeniedException;
import edu.yeditepe.comp301.evcharging.charging.error.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.core.retry.RetryException;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Synchronous call to Reservation Service with Spring RestClient.
 *
 * <ul>
 *   <li>Connection and read timeouts are always set.</li>
 *   <li>GET is safe to repeat, so it is retried a bounded number of times, but only for transient failures:
 *       connection refused/reset and HTTP 502, 503, 504. Timeouts are not retried to avoid stacking delays.</li>
 *   <li>The user's bearer token is forwarded so Reservation Service can apply its own authorization.</li>
 * </ul>
 */
@Component
public class ReservationClient {

    private static final Logger log = LoggerFactory.getLogger(ReservationClient.class);

    private final RestClient restClient;
    private final RetryTemplate retryTemplate;
    private final Set<String> approvedStatuses;
    private final ReservationClientProperties properties;

    public ReservationClient(RestClient.Builder restClientBuilder, ReservationClientProperties properties) {
        this.properties = properties;
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(properties.connectTimeout());
        requestFactory.setReadTimeout(properties.readTimeout());
        this.restClient = restClientBuilder
                .baseUrl(properties.baseUrl())
                .requestFactory(requestFactory)
                .build();
        this.retryTemplate = new RetryTemplate(RetryPolicy.builder()
                .maxRetries(properties.maxAttempts() - 1L)
                .delay(properties.retryDelay())
                .multiplier(2)
                .predicate(ReservationClient::isTransient)
                .build());
        this.approvedStatuses = properties.approvedStatuses().stream()
                .map(status -> status.toUpperCase(Locale.ROOT))
                .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * Loads a reservation or throws an {@link edu.yeditepe.comp301.evcharging.charging.error.ApiException}
     * that already carries the HTTP status to return to the client.
     */
    public Reservation getReservation(long reservationId, String bearerToken) {
        ReservationDetailsResponse response;
        try {
            response = retryTemplate.execute(() -> fetch(reservationId, bearerToken));
        }
        catch (RetryException ex) {
            Throwable failure = ex.getLastException() != null ? ex.getLastException() : ex.getCause();
            throw translate(reservationId, failure, ex.getRetryCount());
        }
        return toReservation(reservationId, response);
    }

    private ReservationDetailsResponse fetch(long reservationId, String bearerToken) {
        return restClient.get()
                .uri("/api/reservations/{id}", reservationId)
                .headers(headers -> headers.setBearerAuth(bearerToken))
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .body(ReservationDetailsResponse.class);
    }

    static boolean isTransient(Throwable failure) {
        if (failure instanceof ResourceAccessException ex) {
            return !(ex.getCause() instanceof SocketTimeoutException);
        }
        if (failure instanceof HttpServerErrorException ex) {
            int status = ex.getStatusCode().value();
            return status == 502 || status == 503 || status == 504;
        }
        return false;
    }

    private RuntimeException translate(long reservationId, Throwable failure, int retryCount) {
        if (failure instanceof ResourceAccessException ex) {
            if (ex.getCause() instanceof SocketTimeoutException) {
                log.warn("Reservation Service timed out for reservation {}", reservationId);
                return DownstreamServiceException.timeout("Reservation Service did not respond within "
                        + properties.readTimeout().toMillis() + " ms. Please try again later.");
            }
            log.warn("Reservation Service unreachable for reservation {} after {} retries: {}",
                    reservationId, retryCount, ex.getMessage());
            return DownstreamServiceException.unavailable(
                    "Reservation Service is unavailable. Please try again later.");
        }
        if (failure instanceof HttpClientErrorException ex) {
            HttpStatus status = HttpStatus.resolve(ex.getStatusCode().value());
            if (status == HttpStatus.NOT_FOUND) {
                return new ResourceNotFoundException("RESERVATION_NOT_FOUND",
                        "Reservation " + reservationId + " was not found.");
            }
            if (status == HttpStatus.FORBIDDEN) {
                return new ResourceAccessDeniedException("RESERVATION_ACCESS_DENIED",
                        "You are not allowed to use reservation " + reservationId + ".");
            }
            log.warn("Reservation Service rejected the request for reservation {} with {}",
                    reservationId, ex.getStatusCode());
            return DownstreamServiceException.badResponse("Reservation Service rejected the request ("
                    + ex.getStatusCode().value() + ").");
        }
        if (failure instanceof HttpServerErrorException ex) {
            log.warn("Reservation Service failed for reservation {} with {} after {} retries",
                    reservationId, ex.getStatusCode(), retryCount);
            return DownstreamServiceException.unavailable(
                    "Reservation Service is unavailable. Please try again later.");
        }
        if (failure instanceof RestClientException ex) {
            log.warn("Unexpected response from Reservation Service for reservation {}", reservationId, ex);
            return DownstreamServiceException.badResponse("Reservation Service returned an unexpected response.");
        }
        log.error("Unexpected error while calling Reservation Service", failure);
        return DownstreamServiceException.badResponse("Reservation Service returned an unexpected response.");
    }

    private Reservation toReservation(long requestedId, ReservationDetailsResponse response) {
        if (response == null || response.userId() == null || response.chargingPointId() == null
                || response.status() == null || response.startTime() == null || response.endTime() == null) {
            throw DownstreamServiceException.badResponse(
                    "Reservation Service returned incomplete data for reservation " + requestedId + ".");
        }
        boolean approved = approvedStatuses.contains(response.status().toUpperCase(Locale.ROOT));
        long id = response.id() != null ? response.id() : requestedId;
        return new Reservation(id, response.userId(), response.chargingPointId(), approved, response.status(),
                response.startTime(), response.endTime(), response.pricePerKwh(), response.currency());
    }
}
