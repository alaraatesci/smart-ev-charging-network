package edu.yeditepe.comp301.station.repository;

import edu.yeditepe.comp301.station.domain.ChargingPoint;
import edu.yeditepe.comp301.station.domain.ChargingPointStatus;
import edu.yeditepe.comp301.station.domain.ConnectorType;
import edu.yeditepe.comp301.station.domain.Station;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Persistence tests against the real Flyway schema and sample dataset (H2 in PostgreSQL mode). */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class StationRepositoryTest {

    @Autowired
    private StationRepository stationRepository;

    @Autowired
    private ChargingPointRepository chargingPointRepository;

    @Test
    void sampleDatasetIsLoadedByFlyway() {
        assertThat(stationRepository.count()).isEqualTo(6);
        assertThat(chargingPointRepository.count()).isEqualTo(14);
    }

    @Test
    void addressSearchIsCaseInsensitive() {
        List<Station> result = stationRepository.findAll(StationSpecifications.addressContains("ATASEHIR"), Sort.by("id"));

        assertThat(result).extracting(Station::getId).containsExactly(2L, 3L);
    }

    @Test
    void addressSearchFoldsTurkishDottedAndDotlessI() {
        assertThat(stationRepository.findAll(StationSpecifications.addressContains("İSTANBUL"), Sort.by("id")))
                .hasSize(4);
        assertThat(stationRepository.findAll(StationSpecifications.addressContains("ızmır"), Sort.by("id")))
                .extracting(Station::getId).containsExactly(6L);
    }

    @Test
    void addressSearchTreatsLikeWildcardsLiterally() {
        assertThat(stationRepository.findAll(StationSpecifications.addressContains("%"), Sort.by("id"))).isEmpty();
        assertThat(stationRepository.findAll(StationSpecifications.addressContains("_"), Sort.by("id"))).isEmpty();
    }

    @Test
    void combinedPointFilterRequiresTheSamePointToMatchBoth() {
        // Station 4 has CCS2 (OUT_OF_ORDER) and CHADEMO (AVAILABLE): it must NOT match CCS2 + AVAILABLE.
        List<Station> result = stationRepository.findAll(
                StationSpecifications.hasPointMatching(ConnectorType.CCS2, ChargingPointStatus.AVAILABLE), Sort.by("id"));

        assertThat(result).extracting(Station::getId).containsExactly(1L, 2L, 5L);
    }

    @Test
    void findsStationsWithOutOfOrderPoints() {
        List<Station> result = stationRepository.findAll(
                StationSpecifications.hasPointMatching(null, ChargingPointStatus.OUT_OF_ORDER), Sort.by("id"));

        assertThat(result).extracting(Station::getId).containsExactly(1L, 2L, 4L, 5L, 6L);
    }

    @Test
    void stationWithChargingPointsIsLoadedInIdOrder() {
        Station station = stationRepository.findWithChargingPointsById(1L).orElseThrow();

        assertThat(station.getChargingPoints()).extracting(ChargingPoint::getId).containsExactly(1L, 2L, 3L);
    }

    @Test
    void persistsNewStationWithBigDecimalTariff() {
        Station station = new Station("New Station", "Test Road 5, Bursa", 40.19, 29.06);
        station.addChargingPoint(new ChargingPoint(ConnectorType.CCS2, new BigDecimal("75.5"), new BigDecimal("10.25"),
                "TRY", ChargingPointStatus.AVAILABLE));

        Station saved = stationRepository.saveAndFlush(station);

        assertThat(saved.getId()).isGreaterThanOrEqualTo(100L);
        ChargingPoint point = chargingPointRepository.findWithStationById(saved.getChargingPoints().getFirst().getId())
                .orElseThrow();
        assertThat(point.getPricePerKwh()).isEqualByComparingTo("10.25");
        assertThat(point.getPowerKw()).isEqualByComparingTo("75.5");
    }
}
