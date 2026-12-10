package reservation_service;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@CrossOrigin(origins = {"http://localhost:5173", "http://127.0.0.1:5173", "http://127.0.0.1:5175"})
@io.swagger.v3.oas.annotations.security.SecurityRequirement(name = "bearerAuth")
@RequestMapping("/api/reservations")
public class ReservationController {

    private final ReservationService reservationService;
    private final JwtService jwtService;

    public ReservationController(ReservationService reservationService, JwtService jwtService) {
        this.jwtService = jwtService;
        this.reservationService = reservationService;
    }

    @PostMapping
    public ResponseEntity<ReservationResponse> createReservation(
            @RequestHeader("Authorization") String authHeader,
            @RequestBody Reservation reservation) {

        String token = authHeader.substring(7);
        Long userId = jwtService.extractUserId(token);

        reservation.setUserId(userId);

        return ResponseEntity.ok(
                ReservationResponse.from(reservationService.createReservation(reservation))
        );
    }

    @GetMapping("/user")
    public ResponseEntity<List<ReservationResponse>> getUserReservations(
            @RequestHeader("Authorization") String authHeader) {

        String token = authHeader.substring(7);
        Long userId = jwtService.extractUserId(token);

        return ResponseEntity.ok(
                reservationService.getReservationsByUser(userId).stream().map(ReservationResponse::from).toList()
        );
    }

    /** Used by Charging Service (with the user's forwarded token) and by the frontend. Owner only. */
    @GetMapping("/{id}")
    public ResponseEntity<ReservationResponse> getReservation(
            @RequestHeader("Authorization") String authHeader,
            @PathVariable Long id) {

        String token = authHeader.substring(7);
        Long userId = jwtService.extractUserId(token);

        return ResponseEntity.ok(
                ReservationResponse.from(reservationService.getReservationForUser(id, userId))
        );
    }

    @PutMapping("/{id}/cancel")
    public ResponseEntity<ReservationResponse> cancelReservation(
            @RequestHeader("Authorization") String authHeader,
            @PathVariable Long id) {

        String token = authHeader.substring(7);
        Long userId = jwtService.extractUserId(token);

        return ResponseEntity.ok(
                ReservationResponse.from(reservationService.cancelReservation(id, userId))
        );
    }
}
