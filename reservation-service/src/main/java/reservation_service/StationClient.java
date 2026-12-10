package reservation_service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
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

    public ChargingPointResponse getChargingPoint(Long chargingPointId) {
        int maxAttempts = 2;

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                return client.get()
                        .uri("/api/charging-points/{id}", chargingPointId)
                        .retrieve()
                        .body(ChargingPointResponse.class);
            } catch (Exception e) {
                if (attempt == maxAttempts) {
                    throw e;
                }
            }
        }

        throw new IllegalStateException("Unable to get charging point");
    }
}
