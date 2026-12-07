package edu.yeditepe.comp301.station.repository;

import edu.yeditepe.comp301.station.domain.ChargingPoint;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ChargingPointRepository extends JpaRepository<ChargingPoint, Long> {

    @EntityGraph(attributePaths = "station")
    Optional<ChargingPoint> findWithStationById(Long id);
}
