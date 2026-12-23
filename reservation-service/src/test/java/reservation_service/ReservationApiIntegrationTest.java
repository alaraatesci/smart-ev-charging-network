package reservation_service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.matchesPattern;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** End-to-end API tests over the full context (H2, Station Service mocked). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ReservationApiIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private StationClient stationClient;

    @MockitoBean
    private ChargingClient chargingClient;

    @Autowired
    private ChargingSessionCompletedListener listener;

    @BeforeEach
    void stationReturnsAvailablePoint() {
        ChargingPointResponse point = new ChargingPointResponse();
        ReflectionTestUtils.setField(point, "status", "AVAILABLE");
        ReflectionTestUtils.setField(point, "pricePerKwh", new BigDecimal("11.90"));
        ReflectionTestUtils.setField(point, "currency", "TRY");
        when(stationClient.getChargingPoint(anyLong())).thenReturn(point);
    }

    @Test
    void registerLoginReserveReadAndCancel() throws Exception {
        String token = registerAndLogin();
        Instant start = Instant.now().plus(Duration.ofHours(3)).truncatedTo(ChronoUnit.SECONDS);
        Instant end = start.plus(Duration.ofHours(1));

        String body = mvc.perform(post("/api/reservations").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"chargingPointId\":2,\"startTime\":\"" + start + "\",\"endTime\":\"" + end + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.pricePerKwh").value(11.90))
                .andExpect(jsonPath("$.currency").value("TRY"))
                .andExpect(jsonPath("$.userId").value(matchesPattern("\\d+")))
                .andExpect(jsonPath("$.startTime").value(start.toString()))
                .andReturn().getResponse().getContentAsString();
        long id = Long.parseLong(body.replaceAll(".*\"id\":(\\d+).*", "$1"));

        // Charging Service contract: GET /api/reservations/{id} with the user's token.
        mvc.perform(get("/api/reservations/" + id).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.chargingPointId").value(2))
                .andExpect(jsonPath("$.endTime").value(end.toString()));

        // Availability: overlapping window is booked, adjacent window (end exclusive) is free.
        mvc.perform(get("/api/charging-points/2/availability")
                        .param("start", start.plus(Duration.ofMinutes(30)).toString())
                        .param("end", end.plus(Duration.ofMinutes(30)).toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.available").value(false));
        mvc.perform(get("/api/charging-points/2/availability")
                        .param("start", end.toString()).param("end", end.plus(Duration.ofHours(1)).toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.available").value(true));

        // Overlapping reservation -> 409
        mvc.perform(post("/api/reservations").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"chargingPointId\":2,\"startTime\":\"" + start + "\",\"endTime\":\"" + end + "\"}"))
                .andExpect(status().isConflict());

        // Another user cannot read it
        String otherToken = registerAndLogin();
        mvc.perform(get("/api/reservations/" + id).header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isForbidden());

        mvc.perform(put("/api/reservations/" + id + "/cancel").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELLED"));
        mvc.perform(get("/api/charging-points/2/availability")
                        .param("start", start.toString()).param("end", end.toString()))
                .andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void reservationsRequireAValidToken() throws Exception {
        mvc.perform(get("/api/reservations/user")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/reservations/1").header("Authorization", "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void availabilityValidatesTheWindow() throws Exception {
        mvc.perform(get("/api/charging-points/2/availability")
                        .param("start", "2026-12-10T10:00:00Z").param("end", "2026-12-10T09:00:00Z"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("'start' must be before 'end'."));
        mvc.perform(get("/api/charging-points/2/availability")
                        .param("start", "tomorrow").param("end", "2026-12-10T09:00:00Z"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void loginErrorsAndDuplicateRegistration() throws Exception {
        String email = "dup-" + UUID.randomUUID() + "@example.com";
        String credentials = "{\"email\":\"" + email + "\",\"password\":\"secret123\"}";
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(credentials))
                .andExpect(status().isOk());
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(credentials))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"wrong-password\"}"))
                .andExpect(status().isUnauthorized());
    }

    /** ChargingSessionCompleted: ACTIVE -> COMPLETED, the point is free again, duplicates change nothing. */
    @Test
    void completedChargingSessionCompletesTheReservation() throws Exception {
        String token = registerAndLogin();
        Instant start = Instant.now().plus(Duration.ofDays(12)).truncatedTo(ChronoUnit.SECONDS);
        long id = reservationId(create(token, "", 11, start));

        listener.onChargingSessionCompleted(new ChargingSessionCompletedEvent(UUID.randomUUID(), 15L, id));
        listener.onChargingSessionCompleted(new ChargingSessionCompletedEvent(UUID.randomUUID(), 15L, id));

        mvc.perform(get("/api/reservations/" + id).header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.status").value("COMPLETED"));
        mvc.perform(get("/api/charging-points/11/availability")
                        .param("start", start.toString()).param("end", start.plus(Duration.ofHours(1)).toString()))
                .andExpect(jsonPath("$.available").value(true));
        mvc.perform(put("/api/reservations/" + id + "/cancel").header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict());
    }

    @Test
    void completionEventDoesNotReopenACancelledReservation() throws Exception {
        String token = registerAndLogin();
        long id = reservationId(create(token, "", 11, Instant.now().plus(Duration.ofDays(13))));
        mvc.perform(put("/api/reservations/" + id + "/cancel").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        listener.onChargingSessionCompleted(new ChargingSessionCompletedEvent(UUID.randomUUID(), 16L, id));

        mvc.perform(get("/api/reservations/" + id).header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    void eventWithoutAKnownReservationIsRejected() {
        assertThatThrownBy(() -> listener.onChargingSessionCompleted(
                new ChargingSessionCompletedEvent(UUID.randomUUID(), 17L, null)))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
        assertThatThrownBy(() -> listener.onChargingSessionCompleted(
                new ChargingSessionCompletedEvent(UUID.randomUUID(), 17L, 987_654_321L)))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
    }

    @Test
    void cancelWhileChargingIsRejectedAndForwardsTheUsersToken() throws Exception {
        String token = registerAndLogin();
        long id = reservationId(create(token, "", 11, Instant.now().plus(Duration.ofDays(14))));
        when(chargingClient.hasSession(id, "Bearer " + token)).thenReturn(true);

        mvc.perform(put("/api/reservations/" + id + "/cancel").header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Charging has already started for this reservation, so it cannot be cancelled."));
        mvc.perform(get("/api/reservations/" + id).header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    /** The request body must not be able to choose the ID: that would overwrite another user's reservation. */
    @Test
    void idInTheRequestBodyCannotOverwriteAnotherUsersReservation() throws Exception {
        String ownerToken = registerAndLogin();
        String otherToken = registerAndLogin();
        Instant start = Instant.now().plus(Duration.ofDays(5)).truncatedTo(ChronoUnit.SECONDS);
        long ownerReservationId = reservationId(create(ownerToken, "", 7, start));

        MockHttpServletResponse response = create(otherToken, "\"id\":" + ownerReservationId + ",", 8, start);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(reservationId(response)).isNotEqualTo(ownerReservationId);
        mvc.perform(get("/api/reservations/" + ownerReservationId).header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.chargingPointId").value(7));
    }

    @Test
    void simultaneousRequestsForTheSameWindowCreateOnlyOneReservation() throws Exception {
        int requests = 8;
        String token = registerAndLogin();
        Instant start = Instant.now().plus(Duration.ofDays(9)).truncatedTo(ChronoUnit.SECONDS);
        CountDownLatch startSignal = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(requests)) {
            for (int i = 0; i < requests; i++) {
                results.add(executor.submit(() -> {
                    startSignal.await();
                    return create(token, "", 9, start).getStatus();
                }));
            }
            startSignal.countDown();
        }

        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> result : results) {
            statuses.add(result.get());
        }
        assertThat(statuses).containsOnlyOnce(200);
        assertThat(statuses).filteredOn(status -> status == 409).hasSize(requests - 1);
    }

    private MockHttpServletResponse create(String token, String extraFields, long pointId, Instant start)
            throws Exception {
        return mvc.perform(post("/api/reservations").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{" + extraFields + "\"chargingPointId\":" + pointId + ",\"startTime\":\"" + start
                                + "\",\"endTime\":\"" + start.plus(Duration.ofHours(1)) + "\"}"))
                .andReturn().getResponse();
    }

    private static long reservationId(MockHttpServletResponse response) throws Exception {
        return Long.parseLong(response.getContentAsString().replaceAll(".*\"id\":(\\d+).*", "$1"));
    }

    private String registerAndLogin() throws Exception {
        String email = "driver-" + UUID.randomUUID() + "@example.com";
        String credentials = "{\"email\":\"" + email + "\",\"password\":\"secret123\"}";
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(credentials))
                .andExpect(status().isOk());
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(credentials))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andReturn().getResponse().getContentAsString();
        return body.replaceAll(".*\"accessToken\":\"([^\"]+)\".*", "$1");
    }
}
