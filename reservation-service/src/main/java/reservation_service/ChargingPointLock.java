package reservation_service;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * One row per charging point. Creating a reservation locks this row, so reservations for the same point are
 * checked and saved one after another. See {@link ReservationRepository#lockChargingPointRow(Long)}.
 */
@Entity
@Table(name = "charging_point_locks")
public class ChargingPointLock {

    @Id
    @Column(name = "charging_point_id")
    private Long chargingPointId;

    protected ChargingPointLock() {
    }
}
