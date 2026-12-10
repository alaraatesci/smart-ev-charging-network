# Station Service API (Student 1)

Base URL: `http://localhost:8081` locally, `http://station-service:8080` inside the Compose network, or `/api/...`
through the frontend (Vite proxy or nginx).
OpenAPI: `GET /v3/api-docs` · Swagger UI: `/swagger-ui.html` · Health: `/actuator/health`

All endpoints below are **public reads** and need no JWT. Station Service has no write endpoints. Errors use
RFC 9457 `application/problem+json`.

## Data ownership

| Data | Owner | Notes |
|---|---|---|
| Stations, charging points, connector, power | **Station Service** | `station_db`, Flyway migrations |
| Physical operating state (`AVAILABLE`, `OUT_OF_ORDER`) | **Station Service** | `status` field. It does *not* say whether a point is free at a given time |
| Current tariff (`pricePerKwh`, `currency`) | **Station Service** | Can change over time |
| Date-based booking availability, conflict prevention | **Reservation Service** (Student 2) | `GET /api/charging-points/{id}/availability`, served by Reservation, **not** by Station |
| Tariff snapshot on a reservation | **Reservation Service** | Copied from Station when the reservation is created |
| Energy, session, bill amount | **Charging / Billing** (Student 3) | Calculated from the reservation's tariff snapshot |

**Pricing handoff.** Station supplies `pricePerKwh` and `currency`. When Student 2 creates a reservation, they
fetch `GET /api/charging-points/{id}` and store (snapshot) both values on the reservation. Student 3 uses that
snapshot for charging and billing, so a later tariff change in Station never changes an existing reservation or
bill.

**Availability handoff.** `status = AVAILABLE` means the point is physically operational. Whether it can be
booked for a time window comes from Reservation Service. The UI shows that result as "availability at the time
of the lookup". Reservation Service must check again for conflicts when the reservation is submitted.

## Resources

`ChargingPoint` (used for point detail and for the points nested in a station):

| Field | Type | Example | Notes |
|---|---|---|---|
| `id` | Long | `2` | |
| `stationId` | Long | `1` | |
| `stationName` | String | `"Kadikoy Moda Charging Hub"` | Convenience field for display |
| `connectorType` | enum | `"CCS2"` | `TYPE_2`, `CCS2`, `CHADEMO` (provisional) |
| `powerKw` | BigDecimal (number) | `120.0` | Maximum power, kW |
| `pricePerKwh` | BigDecimal (number) | `11.90` | Current unit price |
| `currency` | String | `"TRY"` | ISO 4217 code |
| `status` | enum | `"AVAILABLE"` | `AVAILABLE`, `OUT_OF_ORDER` (physical state, provisional) |

`Station`: `id` (Long), `name`, `address`, `latitude`, `longitude` (numbers), and `chargingPoints` (array of
ChargingPoint, ordered by id).

## Endpoints

### `GET /api/stations`

Lists stations, each with all of its charging points, ordered by station id. Every query parameter is optional,
and the filters are combined with AND.

| Parameter | Values | Meaning |
|---|---|---|
| `location` | text, at most 100 characters | Case-insensitive substring search on `address`. Blank means no filter |
| `connectorType` | `TYPE_2` \| `CCS2` \| `CHADEMO` | The station has a point with this connector |
| `status` | `AVAILABLE` \| `OUT_OF_ORDER` | The station has a point with this physical status |

When both `connectorType` and `status` are given, **one single point must match both**. For example, station 4
has an out-of-order CCS2 point and an available CHAdeMO point, so it does *not* match
`connectorType=CCS2&status=AVAILABLE`. Enum values are case-insensitive, and `type-2` is accepted as `TYPE_2`.
Valid filters with no match return `200 []`.

```bash
curl "http://localhost:8081/api/stations?location=kadikoy&connectorType=CCS2&status=AVAILABLE"
```
```json
[
  {
    "id": 1,
    "name": "Kadikoy Moda Charging Hub",
    "address": "Moda Cd. No:12, Kadikoy, Istanbul",
    "latitude": 40.9876,
    "longitude": 29.0259,
    "chargingPoints": [
      {"id": 1, "stationId": 1, "stationName": "Kadikoy Moda Charging Hub", "connectorType": "TYPE_2", "powerKw": 22.0, "pricePerKwh": 7.50, "currency": "TRY", "status": "AVAILABLE"},
      {"id": 2, "stationId": 1, "stationName": "Kadikoy Moda Charging Hub", "connectorType": "CCS2", "powerKw": 120.0, "pricePerKwh": 11.90, "currency": "TRY", "status": "AVAILABLE"},
      {"id": 3, "stationId": 1, "stationName": "Kadikoy Moda Charging Hub", "connectorType": "CHADEMO", "powerKw": 50.0, "pricePerKwh": 9.80, "currency": "TRY", "status": "OUT_OF_ORDER"}
    ]
  }
]
```

### `GET /api/stations/{id}`

Returns one station with its charging points, including out-of-order points. `404` if the station does not exist.

### `GET /api/charging-points/{id}`

Returns the physical status, connector, power, current unit price and currency of one point. Reservation Service
uses this endpoint to validate a point and snapshot its tariff.

```bash
curl http://localhost:8081/api/charging-points/2
```
```json
{"id": 2, "stationId": 1, "stationName": "Kadikoy Moda Charging Hub", "connectorType": "CCS2", "powerKw": 120.0, "pricePerKwh": 11.90, "currency": "TRY", "status": "AVAILABLE"}
```

## Errors

| Status | When | Example `detail` |
|---|---|---|
| 400 | Unknown `connectorType` or `status` | `Invalid value 'TESLA' for parameter 'connectorType'. Allowed values: TYPE_2, CCS2, CHADEMO.` |
| 400 | `location` longer than 100 characters | `Parameter 'location' must be at most 100 characters.` |
| 400 | ID that is not a number, or is ≤ 0 | `Parameter 'id' must be a positive integer.` |
| 404 | Station or point does not exist | `Station with id 999 was not found.` / `Charging point with id 999 was not found.` |
| 404 | Unknown path, for example `/api/charging-points/2/availability` sent to Station | Framework problem detail |
| 500 | Unexpected error (logged on the server, generic message to the client) | `An unexpected error occurred. Please try again later.` |

```json
{"type": "about:blank", "title": "Invalid request parameter", "status": 400,
 "detail": "Invalid value 'TESLA' for parameter 'connectorType'. Allowed values: TYPE_2, CCS2, CHADEMO.",
 "instance": "/api/stations", "parameter": "connectorType"}
```

## Sample dataset

Loaded by Flyway `V2__insert_sample_data.sql` on every fresh database, so the IDs are always the same.

| Station | Points (id: connector, kW, TRY/kWh, status) |
|---|---|
| 1 Kadikoy Moda Charging Hub, Istanbul | 1: TYPE_2 22 7.50 AVAILABLE · 2: CCS2 120 11.90 AVAILABLE · 3: CHADEMO 50 9.80 OUT_OF_ORDER |
| 2 Atasehir Business Park, Istanbul | 4: CCS2 180 12.50 AVAILABLE · 5: CCS2 180 12.50 OUT_OF_ORDER · 6: TYPE_2 11 6.90 AVAILABLE |
| 3 Yeditepe University Campus, Istanbul | 7: TYPE_2 22 6.50 AVAILABLE · 8: TYPE_2 22 6.50 AVAILABLE |
| 4 Besiktas Seaside Parking, Istanbul | 9: CHADEMO 50 9.90 AVAILABLE · 10: CCS2 60 10.40 OUT_OF_ORDER |
| 5 Ankara Kizilay Center, Ankara | 11: CCS2 150 11.20 AVAILABLE · 12: TYPE_2 22 7.20 OUT_OF_ORDER |
| 6 Izmir Alsancak Station, Izmir | 13: TYPE_2 7.4 6.20 AVAILABLE · 14: CHADEMO 50 9.60 OUT_OF_ORDER |

New rows inserted later get IDs from 100 upwards.

## Code map

`station-service/src/main/java/edu/yeditepe/comp301/station/`

| Package | Classes |
|---|---|
| `domain` | `Station`, `ChargingPoint` (JPA entities, internal), `ConnectorType`, `ChargingPointStatus` |
| `repository` | `StationRepository`, `ChargingPointRepository` (fetch graphs), `StationSpecifications` (filters) |
| `service` | `StationService`, `StationSearchCriteria` (filter parsing and validation), `ResourceNotFoundException`, `InvalidFilterException` |
| `api` | `StationController`, `ChargingPointController`, `ApiExceptionHandler` (ProblemDetail), `dto/StationResponse`, `dto/ChargingPointResponse` |
| `config` | `OpenApiConfig`, `WebConfig` (optional CORS) |
