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
    public ResponseEntity<Reservation> createReservation(
            @RequestHeader("Authorization") String authHeader,
            @RequestBody Reservation reservation) {
        String token = authHeader.substring(7);
        Long userId = jwtService.extractUserId(token);
        reservation.setUserId(userId);
        return ResponseEntity.ok(
                reservationService.createReservation(reservation)
        );
    }
    @GetMapping("/user")
    public ResponseEntity<List<Reservation>> getUserReservations(
            @RequestHeader("Authorization") String authHeader) {
        String token = authHeader.substring(7);
        Long userId = jwtService.extractUserId(token);
        return ResponseEntity.ok(
                reservationService.getReservationsByUser(userId)
        );
    }
    @PutMapping("/{id}/cancel")
    public ResponseEntity<Reservation> cancelReservation(
            @RequestHeader("Authorization") String authHeader,
            @PathVariable Long id) {
        String token = authHeader.substring(7);
        Long userId = jwtService.extractUserId(token);
        return ResponseEntity.ok(
                reservationService.cancelReservation(id, userId)
        );
    }
}
