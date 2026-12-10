package reservation_service;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.format.DateTimeParseException;

/**
 * Date-based availability of a charging point, used by the station screens.
 * GET /api/charging-points/{id}/availability?start=2026-12-10T09:00:00Z&end=2026-12-10T10:00:00Z
 * -> {"available": true}. The interval is [start, end): the end is exclusive.
 * The answer is a snapshot; createReservation checks for conflicts again.
 */
@RestController
public class AvailabilityController {

    private final ReservationService reservationService;

    public AvailabilityController(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    @GetMapping("/api/charging-points/{id}/availability")
    public AvailabilityResponse getAvailability(@PathVariable Long id,
                                                @RequestParam String start,
                                                @RequestParam String end) {
        if (id == null || id <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Parameter 'id' must be a positive integer.");
        }
        Instant startTime = parse("start", start);
        Instant endTime = parse("end", end);
        if (!startTime.isBefore(endTime)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "'start' must be before 'end'.");
        }
        return new AvailabilityResponse(!reservationService.isBooked(id, startTime, endTime));
    }

    private static Instant parse(String name, String value) {
        try {
            return Instant.parse(value);
        } catch (DateTimeParseException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Parameter '" + name + "' must be an ISO 8601 UTC timestamp, e.g. 2026-12-10T09:00:00Z.");
        }
    }

    public record AvailabilityResponse(boolean available) {
    }
}
