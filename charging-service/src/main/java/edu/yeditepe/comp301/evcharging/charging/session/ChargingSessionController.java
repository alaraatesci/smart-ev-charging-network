package edu.yeditepe.comp301.evcharging.charging.session;

import java.net.URI;
import java.util.List;

import edu.yeditepe.comp301.evcharging.charging.config.AuthenticatedUser;
import edu.yeditepe.comp301.evcharging.charging.config.OpenApiConfig;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/charging")
@Tag(name = "Charging sessions", description = "Start, stop and view simulated charging sessions")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
@ApiResponse(responseCode = "401", description = "Missing, invalid or expired JWT",
        content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
public class ChargingSessionController {

    private final ChargingSessionService service;
    private final AuthenticatedUser authenticatedUser;

    public ChargingSessionController(ChargingSessionService service, AuthenticatedUser authenticatedUser) {
        this.service = service;
        this.authenticatedUser = authenticatedUser;
    }

    @PostMapping("/sessions")
    @Operation(summary = "Start charging for a confirmed reservation",
            description = "Creates a session (201). If the caller already has an ACTIVE session for the "
                    + "reservation, that session is returned (200). The price is copied from the reservation.")
    @ApiResponse(responseCode = "201", description = "Session started")
    @ApiResponse(responseCode = "200", description = "Session for this reservation is already active")
    @ApiResponse(responseCode = "400", description = "Invalid request body", content = @Content(
            mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "403", description = "Reservation belongs to another user", content = @Content(
            mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Reservation not found", content = @Content(
            mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Session for this reservation is already completed",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "422", description = "Reservation not confirmed, outside its time window or "
            + "without a valid locked price", content = @Content(mediaType = "application/problem+json",
            schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "503", description = "Reservation Service unavailable", content = @Content(
            mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "504", description = "Reservation Service timeout", content = @Content(
            mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public ResponseEntity<ChargingSessionResponse> start(@Valid @RequestBody StartChargingSessionRequest request,
                                                         @AuthenticationPrincipal Jwt jwt) {
        StartChargingResult result = service.start(request.reservationId(), authenticatedUser.userId(jwt),
                jwt.getTokenValue());
        ChargingSessionResponse body = ChargingSessionResponse.from(result.session());
        if (result.created()) {
            return ResponseEntity.created(URI.create("/api/charging/sessions/" + body.id())).body(body);
        }
        return ResponseEntity.ok(body);
    }

    @PostMapping("/sessions/{sessionId}/stop")
    @Operation(summary = "Stop charging",
            description = "Completes the session and records end time, duration and energy. Repeated calls "
                    + "return the same result and publish only one ChargingSessionCompleted event.")
    @ApiResponse(responseCode = "200", description = "Session completed (or was already completed)")
    @ApiResponse(responseCode = "403", description = "Session belongs to another user", content = @Content(
            mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Session not found", content = @Content(
            mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public ChargingSessionResponse stop(@PathVariable long sessionId, @AuthenticationPrincipal Jwt jwt) {
        return ChargingSessionResponse.from(service.stop(sessionId, authenticatedUser.userId(jwt)));
    }

    @GetMapping("/sessions/{sessionId}")
    @Operation(summary = "Get one of the caller's charging sessions")
    @ApiResponse(responseCode = "200", description = "Session found")
    @ApiResponse(responseCode = "403", description = "Session belongs to another user", content = @Content(
            mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Session not found", content = @Content(
            mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
    public ChargingSessionResponse getSession(@PathVariable long sessionId, @AuthenticationPrincipal Jwt jwt) {
        return ChargingSessionResponse.from(service.getSession(sessionId, authenticatedUser.userId(jwt)));
    }

    @GetMapping("/sessions")
    @Operation(summary = "Charging history of the caller, newest first")
    @ApiResponse(responseCode = "200", description = "Sessions of the authenticated user")
    public List<ChargingSessionResponse> history(@AuthenticationPrincipal Jwt jwt) {
        return service.history(authenticatedUser.userId(jwt)).stream()
                .map(ChargingSessionResponse::from)
                .toList();
    }

    @GetMapping("/reservations/{reservationId}/session-status")
    @Operation(summary = "Check whether a reservation is being charged",
            description = "Intended for Reservation Service before it cancels a reservation (call it with the "
                    + "user's bearer token). This is a read-only check and does not lock the reservation.")
    @ApiResponse(responseCode = "200", description = "Status returned (activeSession=false when no session exists)")
    @ApiResponse(responseCode = "403", description = "The session for this reservation belongs to another user",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    public ReservationChargingStatusResponse sessionStatus(@PathVariable long reservationId,
                                                           @AuthenticationPrincipal Jwt jwt) {
        ChargingSession session = service.findSessionForReservation(reservationId, authenticatedUser.userId(jwt));
        if (session == null) {
            return new ReservationChargingStatusResponse(reservationId, false, null, null);
        }
        return new ReservationChargingStatusResponse(reservationId, session.isActive(), session.getId(),
                session.getStatus());
    }
}
