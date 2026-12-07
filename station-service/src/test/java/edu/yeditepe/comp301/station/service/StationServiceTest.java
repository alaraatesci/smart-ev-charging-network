package edu.yeditepe.comp301.station.service;

import edu.yeditepe.comp301.station.api.dto.ChargingPointResponse;
import edu.yeditepe.comp301.station.api.dto.StationResponse;
import edu.yeditepe.comp301.station.domain.ChargingPoint;
import edu.yeditepe.comp301.station.domain.ChargingPointStatus;
import edu.yeditepe.comp301.station.domain.ConnectorType;
import edu.yeditepe.comp301.station.domain.Station;
import edu.yeditepe.comp301.station.repository.ChargingPointRepository;
import edu.yeditepe.comp301.station.repository.StationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StationServiceTest {

    @Mock
    private StationRepository stationRepository;

    @Mock
    private ChargingPointRepository chargingPointRepository;

    @InjectMocks
    private StationService stationService;

    @Test
    void getStationMapsEntityToDtoWithChargingPoints() {
        Station station = sampleStation();
        when(stationRepository.findWithChargingPointsById(1L)).thenReturn(Optional.of(station));

        StationResponse response = stationService.getStation(1L);

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.name()).isEqualTo("Test Station");
        assertThat(response.chargingPoints()).hasSize(2);
        ChargingPointResponse first = response.chargingPoints().getFirst();
        assertThat(first.stationId()).isEqualTo(1L);
        assertThat(first.connectorType()).isEqualTo(ConnectorType.CCS2);
        assertThat(first.pricePerKwh()).isEqualByComparingTo("11.90");
        assertThat(first.currency()).isEqualTo("TRY");
    }

    @Test
    void getStationThrowsNotFoundForUnknownId() {
        when(stationRepository.findWithChargingPointsById(42L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> stationService.getStation(42L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Station with id 42 was not found.");
    }

    @Test
    void getChargingPointReturnsOutOfOrderPointWithTariff() {
        ChargingPoint broken = sampleStation().getChargingPoints().get(1);
        when(chargingPointRepository.findWithStationById(11L)).thenReturn(Optional.of(broken));

        ChargingPointResponse response = stationService.getChargingPoint(11L);

        assertThat(response.status()).isEqualTo(ChargingPointStatus.OUT_OF_ORDER);
        assertThat(response.powerKw()).isEqualByComparingTo("22");
        assertThat(response.stationName()).isEqualTo("Test Station");
    }

    @Test
    void getChargingPointThrowsNotFoundForUnknownId() {
        when(chargingPointRepository.findWithStationById(7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> stationService.getChargingPoint(7L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Charging point with id 7 was not found.");
    }

    @Test
    @SuppressWarnings("unchecked")
    void findStationsQueriesSortedById() {
        when(stationRepository.findAll(any(Specification.class), eq(Sort.by("id"))))
                .thenReturn(List.of(sampleStation()));

        List<StationResponse> result = stationService.findStations(StationSearchCriteria.none());

        assertThat(result).extracting(StationResponse::name).containsExactly("Test Station");
        verify(stationRepository).findAll(any(Specification.class), eq(Sort.by("id")));
    }

    @Test
    void findStationsReturnsEmptyListWhenNothingMatches() {
        when(stationRepository.findAll(any(Specification.class), any(Sort.class))).thenReturn(List.of());

        assertThat(stationService.findStations(StationSearchCriteria.parse("nowhere", "CHADEMO", "AVAILABLE")))
                .isEmpty();
    }

    private static Station sampleStation() {
        Station station = new Station("Test Station", "Test Street 1, Istanbul", 41.0, 29.0);
        ReflectionTestUtils.setField(station, "id", 1L);
        ChargingPoint fast = new ChargingPoint(ConnectorType.CCS2, new BigDecimal("120.0"), new BigDecimal("11.90"),
                "TRY", ChargingPointStatus.AVAILABLE);
        ChargingPoint broken = new ChargingPoint(ConnectorType.TYPE_2, new BigDecimal("22.0"), new BigDecimal("7.50"),
                "TRY", ChargingPointStatus.OUT_OF_ORDER);
        ReflectionTestUtils.setField(fast, "id", 10L);
        ReflectionTestUtils.setField(broken, "id", 11L);
        station.addChargingPoint(fast);
        station.addChargingPoint(broken);
        return station;
    }
}
