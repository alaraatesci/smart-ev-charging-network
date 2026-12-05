package reservation_service;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@CrossOrigin(origins = "http://localhost:5173")
@RequestMapping("/api/reservations")
public class ReservationController {

    private final ReservationService reservationService;

    public ReservationController(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    @PostMapping
    public ResponseEntity<Reservation> createReservation(
            @RequestBody Reservation reservation) {
        return ResponseEntity.ok(
                reservationService.createReservation(reservation)
        );
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<List<Reservation>> getUserReservations(
            @PathVariable Long userId) {
        return ResponseEntity.ok(
                reservationService.getReservationsByUser(userId)
        );
    }

    @PutMapping("/{id}/cancel")
    public ResponseEntity<Reservation> cancelReservation(
            @PathVariable Long id) {
        return ResponseEntity.ok(
                reservationService.cancelReservation(id)
        );
    }
}
