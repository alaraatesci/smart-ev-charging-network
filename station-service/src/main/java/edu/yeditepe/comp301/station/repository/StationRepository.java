package edu.yeditepe.comp301.station.repository;

import edu.yeditepe.comp301.station.domain.Station;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.Optional;

public interface StationRepository extends JpaRepository<Station, Long>, JpaSpecificationExecutor<Station> {

    @Override
    @EntityGraph(attributePaths = "chargingPoints")
    List<Station> findAll(Specification<Station> spec, Sort sort);

    @EntityGraph(attributePaths = "chargingPoints")
    Optional<Station> findWithChargingPointsById(Long id);
}
