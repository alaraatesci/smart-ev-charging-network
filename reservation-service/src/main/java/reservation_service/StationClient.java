package reservation_service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

@Component
public class StationClient {

    private final RestClient client;

    public StationClient(
            RestClient.Builder builder,
            @Value("${station.service.url:http://localhost:8081}") String baseUrl) {

        this.client = builder
                .baseUrl(baseUrl)
                .build();
    }

    /**
     * GET is safe to repeat, so one retry is made for transient failures. Client errors such as 404
     * (charging point does not exist) are not retried and are passed to the caller.
     */
    public ChargingPointResponse getChargingPoint(Long chargingPointId) {
        int maxAttempts = 2;

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                return client.get()
                        .uri("/api/charging-points/{id}", chargingPointId)
                        .retrieve()
                        .body(ChargingPointResponse.class);
            } catch (HttpClientErrorException e) {
                throw e;
            } catch (Exception e) {
                if (attempt == maxAttempts) {
                    throw e;
                }
            }
        }

        throw new IllegalStateException("Unable to get charging point");
    }
}
