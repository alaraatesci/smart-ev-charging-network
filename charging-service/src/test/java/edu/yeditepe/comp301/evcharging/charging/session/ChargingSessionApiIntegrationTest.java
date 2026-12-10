package edu.yeditepe.comp301.evcharging.charging.session;

import java.time.Duration;

import edu.yeditepe.comp301.evcharging.charging.messaging.OutboxEvent;
import edu.yeditepe.comp301.evcharging.charging.messaging.OutboxEventStatus;
import edu.yeditepe.comp301.evcharging.charging.support.AbstractIntegrationTest;
import edu.yeditepe.comp301.evcharging.charging.support.TestJwts;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** REST API tests through the real security filter chain, H2 database and a real HTTP reservation stub. */
class ChargingSessionApiIntegrationTest extends AbstractIntegrationTest {

    private ResultActions start(long reservationId, String userId) throws Exception {
        return mockMvc.perform(post("/api/charging/sessions")
                .header(HttpHeaders.AUTHORIZATION, TestJwts.bearer(userId))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"reservationId\":" + reservationId + "}"));
    }

    private ResultActions stop(long sessionId, String userId) throws Exception {
        return mockMvc.perform(post("/api/charging/sessions/{id}/stop", sessionId)
                .header(HttpHeaders.AUTHORIZATION, TestJwts.bearer(userId)));
    }

    private long startedSessionId(long reservationId) throws Exception {
        givenValidReservation(reservationId);
        start(reservationId, USER).andExpect(status().isCreated()).andReturn();
        return sessionRepository.findByReservationId(reservationId).orElseThrow().getId();
    }

    @Nested
    class StartCharging {

        @Test
        void validReservationStartsSessionWithLockedPrice() throws Exception {
            givenValidReservation(42);

            start(42, USER)
                    .andExpect(status().isCreated())
                    .andExpect(header().string(HttpHeaders.LOCATION, containsString("/api/charging/sessions/")))
                    .andExpect(jsonPath("$.reservationId").value(42))
                    .andExpect(jsonPath("$.userId").value(USER))
                    .andExpect(jsonPath("$.chargingPointId").value(7))
                    .andExpect(jsonPath("$.status").value("ACTIVE"))
                    .andExpect(jsonPath("$.startedAt").value("2026-12-05T12:30:00Z"))
                    .andExpect(jsonPath("$.pricePerKwh").value(8.0))
                    .andExpect(jsonPath("$.currency").value("TRY"))
                    .andExpect(jsonPath("$.endedAt").doesNotExist());

            assertThat(RESERVATIONS.lastAuthorizationHeader()).startsWith("Bearer ");
        }

        @Test
        void repeatedStartWhileActiveReturnsTheSameSession() throws Exception {
            long sessionId = startedSessionId(42);

            start(42, USER)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(sessionId))
                    .andExpect(jsonPath("$.status").value("ACTIVE"));
            assertThat(sessionRepository.count()).isEqualTo(1);
        }

        @Test
        void startAfterCompletionReturnsConflict() throws Exception {
            long sessionId = startedSessionId(42);
            stop(sessionId, USER).andExpect(status().isOk());

            start(42, USER)
                    .andExpect(status().isConflict())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.errorCode").value("SESSION_ALREADY_COMPLETED"));
        }

        @Test
        void expiredReservationIsRejected() throws Exception {
            RESERVATIONS.willReturnReservation(43, USER, "CONFIRMED", NOW.minus(Duration.ofHours(2)),
                    NOW.minus(Duration.ofHours(1)), "8.00", "TRY");

            start(43, USER)
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.status").value(422))
                    .andExpect(jsonPath("$.errorCode").value("RESERVATION_EXPIRED"));
            assertThat(sessionRepository.count()).isZero();
        }

        @Test
        void cancelledReservationIsRejected() throws Exception {
            RESERVATIONS.willReturnReservation(44, USER, "CANCELLED", WINDOW_START, WINDOW_END, "8.00", "TRY");

            start(44, USER)
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.errorCode").value("RESERVATION_NOT_CONFIRMED"));
        }

        @Test
        void reservationWithoutLockedPriceIsRejected() throws Exception {
            RESERVATIONS.willReturnReservation(45, USER, "CONFIRMED", WINDOW_START, WINDOW_END, null, "TRY");

            start(45, USER)
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.errorCode").value("RESERVATION_PRICE_INVALID"));
        }

        @Test
        void reservationOfAnotherUserIsForbidden() throws Exception {
            RESERVATIONS.willReturnReservation(46, OTHER_USER, "CONFIRMED", WINDOW_START, WINDOW_END, "8.00", "TRY");

            start(46, USER)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.errorCode").value("RESERVATION_OWNED_BY_ANOTHER_USER"));
            assertThat(sessionRepository.count()).isZero();
        }

        @Test
        void unknownReservationIsNotFound() throws Exception {
            start(999, USER)
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.errorCode").value("RESERVATION_NOT_FOUND"));
        }

        @Test
        void reservationServiceTimeoutReturns504AndSavesNothing() throws Exception {
            RESERVATIONS.willReturnReservation(47, USER, "CONFIRMED", WINDOW_START, WINDOW_END, "8.00", "TRY", 2_000);

            start(47, USER)
                    .andExpect(status().isGatewayTimeout())
                    .andExpect(jsonPath("$.errorCode").value("RESERVATION_SERVICE_TIMEOUT"));
            assertThat(sessionRepository.count()).isZero();
        }

        @Test
        void reservationServiceUnavailableReturns503AfterBoundedRetries() throws Exception {
            RESERVATIONS.willReturn(48, 503, "{}", 0);

            start(48, USER)
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.errorCode").value("RESERVATION_SERVICE_UNAVAILABLE"))
                    .andExpect(jsonPath("$.detail").value("Reservation Service is unavailable. Please try again later."));
            assertThat(RESERVATIONS.hits(48)).isEqualTo(3);
            assertThat(sessionRepository.count()).isZero();
        }

        @Test
        void missingReservationIdIsInvalidInput() throws Exception {
            mockMvc.perform(post("/api/charging/sessions")
                            .header(HttpHeaders.AUTHORIZATION, TestJwts.bearer(USER))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.errors[0].field").value("reservationId"));
        }

        @Test
        void negativeReservationIdIsInvalidInput() throws Exception {
            start(-5, USER)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[0].message").value("reservationId must be a positive number"));
        }

        @Test
        void malformedJsonIsInvalidInput() throws Exception {
            mockMvc.perform(post("/api/charging/sessions")
                            .header(HttpHeaders.AUTHORIZATION, TestJwts.bearer(USER))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"reservationId\":"))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        }
    }

    @Nested
    class StopCharging {

        @Test
        void stopRecordsEndTimeDurationEnergyAndOutboxEvent() throws Exception {
            long sessionId = startedSessionId(42);
            CLOCK.advance(Duration.ofSeconds(60)); // 720 kW for 60 s = 12 kWh

            stop(sessionId, USER)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("COMPLETED"))
                    .andExpect(jsonPath("$.endedAt").value("2026-12-05T12:31:00Z"))
                    .andExpect(jsonPath("$.durationSeconds").value(60))
                    .andExpect(jsonPath("$.energyKwh").value(12.0));

            OutboxEvent event = outboxEventRepository.findAll().getFirst();
            assertThat(event.getStatus()).isEqualTo(OutboxEventStatus.PENDING);
            assertThat(event.getSessionId()).isEqualTo(sessionId);
            assertThat(event.getPayload()).contains("\"sessionId\":" + sessionId, "\"userId\":\"demo-user-1\"",
                    "\"energyKwh\":12.000", "\"pricePerKwh\":8.0000", "\"currency\":\"TRY\"",
                    "\"completedAt\":\"2026-12-05T12:31:00Z\"", "\"eventId\":\"" + event.getEventId() + "\"");
        }

        @Test
        void lockedReservationTariffIsUsedEvenIfTheTariffChangesLater() throws Exception {
            long sessionId = startedSessionId(42); // locked price: 8.00 TRY/kWh
            // Station Service raises the tariff; a new reservation would now be priced at 10.00 TRY/kWh.
            RESERVATIONS.willReturnReservation(42, USER, "CONFIRMED", WINDOW_START, WINDOW_END, "10.00", "TRY");
            CLOCK.advance(Duration.ofSeconds(60));

            stop(sessionId, USER)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.energyKwh").value(12.0))
                    .andExpect(jsonPath("$.pricePerKwh").value(8.0));

            // 12 kWh x 8 TRY/kWh = 96.00 TRY is what Billing will calculate from this event.
            assertThat(outboxEventRepository.findAll().getFirst().getPayload())
                    .contains("\"energyKwh\":12.000", "\"pricePerKwh\":8.0000")
                    .doesNotContain("10.00");
        }

        @Test
        void repeatedStopKeepsOriginalValuesAndOneEvent() throws Exception {
            long sessionId = startedSessionId(42);
            CLOCK.advance(Duration.ofSeconds(60));
            stop(sessionId, USER).andExpect(status().isOk());

            CLOCK.advance(Duration.ofMinutes(10));
            stop(sessionId, USER)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.endedAt").value("2026-12-05T12:31:00Z"))
                    .andExpect(jsonPath("$.energyKwh").value(12.0));
            assertThat(outboxEventRepository.countBySessionId(sessionId)).isEqualTo(1);
        }

        @Test
        void anotherUserCannotStopTheSession() throws Exception {
            long sessionId = startedSessionId(42);

            stop(sessionId, OTHER_USER)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.errorCode").value("SESSION_OWNED_BY_ANOTHER_USER"));
            assertThat(sessionRepository.findById(sessionId).orElseThrow().isActive()).isTrue();
        }

        @Test
        void unknownSessionIsNotFound() throws Exception {
            stop(12345, USER).andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.errorCode").value("SESSION_NOT_FOUND"));
        }
    }

    @Nested
    class ReadSessions {

        @Test
        void ownerCanReadSession() throws Exception {
            long sessionId = startedSessionId(42);

            mockMvc.perform(get("/api/charging/sessions/{id}", sessionId)
                            .header(HttpHeaders.AUTHORIZATION, TestJwts.bearer(USER)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(sessionId));
        }

        @Test
        void anotherUserCannotReadSession() throws Exception {
            long sessionId = startedSessionId(42);

            mockMvc.perform(get("/api/charging/sessions/{id}", sessionId)
                            .header(HttpHeaders.AUTHORIZATION, TestJwts.bearer(OTHER_USER)))
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        }

        @Test
        void historyContainsOnlyTheCallersSessionsNewestFirst() throws Exception {
            startedSessionId(42);
            CLOCK.advance(Duration.ofMinutes(1));
            startedSessionId(43);
            RESERVATIONS.willReturnReservation(50, OTHER_USER, "CONFIRMED", WINDOW_START, WINDOW_END, "8.00", "TRY");
            start(50, OTHER_USER).andExpect(status().isCreated());

            mockMvc.perform(get("/api/charging/sessions").header(HttpHeaders.AUTHORIZATION, TestJwts.bearer(USER)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)))
                    .andExpect(jsonPath("$[0].reservationId").value(43))
                    .andExpect(jsonPath("$[1].reservationId").value(42));
        }

        @Test
        void sessionStatusReportsActiveSessionForReservation() throws Exception {
            long sessionId = startedSessionId(42);

            mockMvc.perform(get("/api/charging/reservations/42/session-status")
                            .header(HttpHeaders.AUTHORIZATION, TestJwts.bearer(USER)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.activeSession").value(true))
                    .andExpect(jsonPath("$.sessionId").value(sessionId));

            mockMvc.perform(get("/api/charging/reservations/77/session-status")
                            .header(HttpHeaders.AUTHORIZATION, TestJwts.bearer(USER)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.activeSession").value(false));
        }

        @Test
        void nonNumericSessionIdIsInvalidInput() throws Exception {
            mockMvc.perform(get("/api/charging/sessions/abc").header(HttpHeaders.AUTHORIZATION, TestJwts.bearer(USER)))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        }
    }

    @Nested
    class Authentication {

        @Test
        void missingTokenIsUnauthorized() throws Exception {
            mockMvc.perform(get("/api/charging/sessions"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.status").value(401))
                    .andExpect(jsonPath("$.errorCode").value("AUTHENTICATION_REQUIRED"));
        }

        @Test
        void expiredTokenIsUnauthorized() throws Exception {
            mockMvc.perform(get("/api/charging/sessions")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + TestJwts.expiredForUser(USER)))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.errorCode").value("INVALID_TOKEN"));
        }

        @Test
        void tokenWithWrongSignatureIsUnauthorized() throws Exception {
            mockMvc.perform(get("/api/charging/sessions")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + TestJwts.signedWithWrongSecret(USER)))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.errorCode").value("INVALID_TOKEN"));
        }

        @Test
        void tokenWithoutSubjectIsUnauthorized() throws Exception {
            mockMvc.perform(get("/api/charging/sessions")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + TestJwts.withoutSubject()))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        void malformedTokenIsUnauthorized() throws Exception {
            mockMvc.perform(post("/api/charging/sessions")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer not-a-jwt")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"reservationId\":42}"))
                    .andExpect(status().isUnauthorized());
            assertThat(sessionRepository.count()).isZero();
        }

        @Test
        void healthAndOpenApiArePublic() throws Exception {
            mockMvc.perform(get("/actuator/health/liveness")).andExpect(status().isOk());
            mockMvc.perform(get("/v3/api-docs"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.info.title").value("Charging Service API"))
                    .andExpect(jsonPath("$.paths['/api/charging/sessions']").exists())
                    .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"));
        }
    }
}
