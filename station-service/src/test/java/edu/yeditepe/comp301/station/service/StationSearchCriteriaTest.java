package edu.yeditepe.comp301.station.service;

import edu.yeditepe.comp301.station.domain.ChargingPointStatus;
import edu.yeditepe.comp301.station.domain.ConnectorType;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StationSearchCriteriaTest {

    @Test
    void parsesValidFiltersCaseInsensitively() {
        StationSearchCriteria criteria = StationSearchCriteria.parse("  Kadikoy ", "ccs2", "available");

        assertThat(criteria.location()).isEqualTo("Kadikoy");
        assertThat(criteria.connectorType()).isEqualTo(ConnectorType.CCS2);
        assertThat(criteria.status()).isEqualTo(ChargingPointStatus.AVAILABLE);
        assertThat(criteria.hasPointFilter()).isTrue();
    }

    @Test
    void acceptsHyphenatedEnumValues() {
        assertThat(StationSearchCriteria.parse(null, "type-2", "out-of-order"))
                .isEqualTo(new StationSearchCriteria(null, ConnectorType.TYPE_2, ChargingPointStatus.OUT_OF_ORDER));
    }

    @Test
    void treatsMissingOrBlankFiltersAsNoFilter() {
        StationSearchCriteria criteria = StationSearchCriteria.parse(" ", "", null);

        assertThat(criteria).isEqualTo(StationSearchCriteria.none());
        assertThat(criteria.hasPointFilter()).isFalse();
    }

    @Test
    void rejectsUnknownConnectorTypeWithAllowedValues() {
        assertThatThrownBy(() -> StationSearchCriteria.parse(null, "TESLA", null))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessage("Invalid value 'TESLA' for parameter 'connectorType'. Allowed values: TYPE_2, CCS2, CHADEMO.")
                .extracting("parameter").isEqualTo("connectorType");
    }

    @Test
    void rejectsUnknownStatus() {
        assertThatThrownBy(() -> StationSearchCriteria.parse(null, null, "BROKEN"))
                .isInstanceOf(InvalidFilterException.class)
                .extracting("parameter").isEqualTo("status");
    }

    @Test
    void rejectsTooLongLocation() {
        String tooLong = "x".repeat(StationSearchCriteria.MAX_LOCATION_LENGTH + 1);

        assertThatThrownBy(() -> StationSearchCriteria.parse(tooLong, null, null))
                .isInstanceOf(InvalidFilterException.class)
                .hasMessageContaining("at most 100 characters");
    }
}
