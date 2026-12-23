package reservation_service;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/** Contract with Charging Service: GET /api/charging/reservations/{id}/session-status. */
class ChargingClientTest {

    private static final String URL = "http://charging/api/charging/reservations/42/session-status";

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final ChargingClient client = new ChargingClient(builder, "http://charging");

    @Test
    void readsWhetherASessionExistsAndForwardsTheToken() {
        server.expect(requestTo(URL)).andExpect(header("Authorization", "Bearer t")).andRespond(json(
                "{\"reservationId\":42,\"activeSession\":false,\"sessionId\":null,\"sessionStatus\":null}"));
        server.expect(requestTo(URL)).andRespond(json(
                "{\"reservationId\":42,\"activeSession\":true,\"sessionId\":15,\"sessionStatus\":\"ACTIVE\"}"));
        server.expect(requestTo(URL)).andRespond(json(
                "{\"reservationId\":42,\"activeSession\":false,\"sessionId\":15,\"sessionStatus\":\"COMPLETED\"}"));

        assertThat(client.hasSession(42L, "Bearer t")).isFalse();
        assertThat(client.hasSession(42L, "Bearer t")).isTrue();
        assertThat(client.hasSession(42L, "Bearer t")).isTrue();
        server.verify();
    }

    @Test
    void retriesOnceAfterAServerErrorButNotAfterAClientError() {
        server.expect(requestTo(URL)).andRespond(withServerError());
        server.expect(requestTo(URL)).andRespond(json("{\"reservationId\":42,\"activeSession\":false}"));
        assertThat(client.hasSession(42L, "Bearer t")).isFalse();
        server.verify();

        server.reset();
        server.expect(ExpectedCount.once(), requestTo(URL)).andRespond(withStatus(HttpStatus.FORBIDDEN));
        assertThatThrownBy(() -> client.hasSession(42L, "Bearer t")).isInstanceOf(HttpClientErrorException.class);
        server.verify();
    }

    private static org.springframework.test.web.client.ResponseCreator json(String body) {
        return withSuccess(body, MediaType.APPLICATION_JSON);
    }
}
