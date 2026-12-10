package edu.yeditepe.comp301.station.repository;

import edu.yeditepe.comp301.station.domain.ChargingPoint;
import edu.yeditepe.comp301.station.domain.ChargingPointStatus;
import edu.yeditepe.comp301.station.domain.ConnectorType;
import edu.yeditepe.comp301.station.domain.Station;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Query building blocks for {@code GET /api/stations}. */
public final class StationSpecifications {

    private StationSpecifications() {
    }

    /** Case-insensitive "contains" search on the station address. */
    public static Specification<Station> addressContains(String location) {
        String pattern = "%" + escapeLike(normalize(location)) + "%";
        return (root, query, cb) -> cb.like(cb.lower(root.get("address")), pattern, '\\');
    }

    /**
     * Station has at least one charging point that satisfies ALL given point-level filters.
     * Both filters are evaluated against the same point, so a station with a CCS2 point that is
     * out of order and a TYPE_2 point that is available does NOT match {@code CCS2 + AVAILABLE}.
     */
    public static Specification<Station> hasPointMatching(ConnectorType connectorType, ChargingPointStatus status) {
        return (root, query, cb) -> {
            Subquery<Long> sub = query.subquery(Long.class);
            Root<ChargingPoint> point = sub.from(ChargingPoint.class);
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(point.get("station"), root));
            if (connectorType != null) {
                predicates.add(cb.equal(point.get("connectorType"), connectorType));
            }
            if (status != null) {
                predicates.add(cb.equal(point.get("status"), status));
            }
            sub.select(point.get("id")).where(predicates.toArray(Predicate[]::new));
            return cb.exists(sub);
        };
    }

    /**
     * Lower-cases with the root locale and folds the Turkish dotted/dotless I so that
     * "ISTANBUL", "İstanbul" and "istanbul" all match the ASCII sample addresses.
     */
    static String normalize(String value) {
        return value.replace('İ', 'i').replace('ı', 'i').toLowerCase(Locale.ROOT);
    }

    static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
