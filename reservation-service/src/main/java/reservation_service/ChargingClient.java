package reservation_service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

/** Asks Charging Service (Student 3) whether a reservation has been charged. */
@Component
public class ChargingClient {

    private static final int MAX_ATTEMPTS = 2;

    private final RestClient client;

    public ChargingClient(
            RestClient.Builder builder,
            @Value("${charging.service.url:http://localhost:8083}") String baseUrl) {

        this.client = builder.clone()
                .baseUrl(baseUrl)
                .build();
    }

    /**
     * True when a charging session exists for the reservation, active or completed. The user's own bearer token is
     * forwarded. GET is safe to repeat, so one retry is made for transient failures; client errors are not retried.
     */
    public boolean hasSession(Long reservationId, String authorizationHeader) {
        for (int attempt = 1; ; attempt++) {
            try {
                SessionStatus status = client.get()
                        .uri("/api/charging/reservations/{id}/session-status", reservationId)
                        .header("Authorization", authorizationHeader)
                        .retrieve()
                        .body(SessionStatus.class);
                if (status == null) {
                    throw new IllegalStateException("Charging Service returned an empty response");
                }
                return status.sessionId() != null;
            } catch (HttpClientErrorException e) {
                throw e;
            } catch (RuntimeException e) {
                if (attempt == MAX_ATTEMPTS) {
                    throw e;
                }
            }
        }
    }

    /** The part of Charging's response that is needed here; sessionId is null when charging never started. */
    record SessionStatus(Long sessionId) {
    }
}
