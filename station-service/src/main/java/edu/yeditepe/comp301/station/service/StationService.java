package edu.yeditepe.comp301.station.service;

import edu.yeditepe.comp301.station.api.dto.ChargingPointResponse;
import edu.yeditepe.comp301.station.api.dto.StationResponse;
import edu.yeditepe.comp301.station.domain.Station;
import edu.yeditepe.comp301.station.repository.ChargingPointRepository;
import edu.yeditepe.comp301.station.repository.StationRepository;
import edu.yeditepe.comp301.station.repository.StationSpecifications;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Read-side business logic for stations and charging points. */
@Service
@Transactional(readOnly = true)
public class StationService {

    private final StationRepository stationRepository;
    private final ChargingPointRepository chargingPointRepository;

    public StationService(StationRepository stationRepository, ChargingPointRepository chargingPointRepository) {
        this.stationRepository = stationRepository;
        this.chargingPointRepository = chargingPointRepository;
    }

    public List<StationResponse> findStations(StationSearchCriteria criteria) {
        return stationRepository.findAll(toSpecification(criteria), Sort.by("id")).stream()
                .map(StationResponse::from)
                .toList();
    }

    public StationResponse getStation(Long id) {
        return stationRepository.findWithChargingPointsById(id)
                .map(StationResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Station", id));
    }

    public ChargingPointResponse getChargingPoint(Long id) {
        return chargingPointRepository.findWithStationById(id)
                .map(ChargingPointResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Charging point", id));
    }

    static Specification<Station> toSpecification(StationSearchCriteria criteria) {
        Specification<Station> spec = Specification.unrestricted();
        if (criteria.location() != null) {
            spec = spec.and(StationSpecifications.addressContains(criteria.location()));
        }
        if (criteria.hasPointFilter()) {
            spec = spec.and(StationSpecifications.hasPointMatching(criteria.connectorType(), criteria.status()));
        }
        return spec;
    }
}
