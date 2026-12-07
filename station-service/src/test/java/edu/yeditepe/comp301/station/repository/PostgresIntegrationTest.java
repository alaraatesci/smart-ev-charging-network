package edu.yeditepe.comp301.station.repository;

import edu.yeditepe.comp301.station.domain.ChargingPointStatus;
import edu.yeditepe.comp301.station.domain.ConnectorType;
import edu.yeditepe.comp301.station.domain.Station;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.domain.Sort;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs the Flyway migrations and the station queries against a real PostgreSQL 17 container.
 * Skipped automatically when no Docker runtime is available (e.g. a laptop without Docker).
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers(disabledWithoutDocker = true)
class PostgresIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @Autowired
    private StationRepository stationRepository;

    @Test
    void migrationsAndFiltersWorkOnPostgres() {
        assertThat(stationRepository.count()).isEqualTo(6);
        assertThat(stationRepository.findAll(
                        StationSpecifications.addressContains("izmir")
                                .and(StationSpecifications.hasPointMatching(ConnectorType.TYPE_2, ChargingPointStatus.AVAILABLE)),
                        Sort.by("id")))
                .extracting(Station::getId).containsExactly(6L);
    }
}
