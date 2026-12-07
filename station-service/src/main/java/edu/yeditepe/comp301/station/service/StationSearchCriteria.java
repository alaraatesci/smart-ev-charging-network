package edu.yeditepe.comp301.station.service;

import edu.yeditepe.comp301.station.domain.ChargingPointStatus;
import edu.yeditepe.comp301.station.domain.ConnectorType;

import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Validated filters for the station list. All fields are optional; {@code null} means "no filter".
 *
 * @param location      case-insensitive substring of the station address
 * @param connectorType connector type a single point must have
 * @param status        physical status the same point must have
 */
public record StationSearchCriteria(String location, ConnectorType connectorType, ChargingPointStatus status) {

    public static final int MAX_LOCATION_LENGTH = 100;

    public static StationSearchCriteria none() {
        return new StationSearchCriteria(null, null, null);
    }

    /** Parses raw query parameters and throws {@link InvalidFilterException} for invalid values. */
    public static StationSearchCriteria parse(String location, String connectorType, String status) {
        return new StationSearchCriteria(
                parseLocation(location),
                parseEnum("connectorType", connectorType, ConnectorType.class),
                parseEnum("status", status, ChargingPointStatus.class));
    }

    public boolean hasPointFilter() {
        return connectorType != null || status != null;
    }

    private static String parseLocation(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.strip();
        if (trimmed.length() > MAX_LOCATION_LENGTH) {
            throw new InvalidFilterException("location",
                    "Parameter 'location' must be at most " + MAX_LOCATION_LENGTH + " characters.");
        }
        return trimmed;
    }

    private static <E extends Enum<E>> E parseEnum(String parameter, String raw, Class<E> type) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String normalized = raw.strip().toUpperCase(Locale.ROOT).replace('-', '_');
        try {
            return Enum.valueOf(type, normalized);
        } catch (IllegalArgumentException ex) {
            String allowed = Arrays.stream(type.getEnumConstants()).map(Enum::name).collect(Collectors.joining(", "));
            throw new InvalidFilterException(parameter,
                    "Invalid value '" + raw + "' for parameter '" + parameter + "'. Allowed values: " + allowed + ".");
        }
    }
}
