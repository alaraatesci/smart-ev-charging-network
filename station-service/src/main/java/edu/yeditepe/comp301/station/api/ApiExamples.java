package edu.yeditepe.comp301.station.api;

/** Example payloads shown in Swagger UI. */
final class ApiExamples {

    private ApiExamples() {
    }

    static final String STATION_LIST = """
            [
              {
                "id": 1,
                "name": "Kadikoy Moda Charging Hub",
                "address": "Moda Cd. No:12, Kadikoy, Istanbul",
                "latitude": 40.9876,
                "longitude": 29.0259,
                "chargingPoints": [
                  {"id": 1, "stationId": 1, "stationName": "Kadikoy Moda Charging Hub", "connectorType": "TYPE_2",
                   "powerKw": 22.0, "pricePerKwh": 7.50, "currency": "TRY", "status": "AVAILABLE"},
                  {"id": 2, "stationId": 1, "stationName": "Kadikoy Moda Charging Hub", "connectorType": "CCS2",
                   "powerKw": 120.0, "pricePerKwh": 11.90, "currency": "TRY", "status": "AVAILABLE"}
                ]
              }
            ]""";

    static final String STATION = """
            {
              "id": 1,
              "name": "Kadikoy Moda Charging Hub",
              "address": "Moda Cd. No:12, Kadikoy, Istanbul",
              "latitude": 40.9876,
              "longitude": 29.0259,
              "chargingPoints": [
                {"id": 1, "stationId": 1, "stationName": "Kadikoy Moda Charging Hub", "connectorType": "TYPE_2",
                 "powerKw": 22.0, "pricePerKwh": 7.50, "currency": "TRY", "status": "AVAILABLE"},
                {"id": 3, "stationId": 1, "stationName": "Kadikoy Moda Charging Hub", "connectorType": "CHADEMO",
                 "powerKw": 50.0, "pricePerKwh": 9.80, "currency": "TRY", "status": "OUT_OF_ORDER"}
              ]
            }""";

    static final String CHARGING_POINT = """
            {"id": 2, "stationId": 1, "stationName": "Kadikoy Moda Charging Hub", "connectorType": "CCS2",
             "powerKw": 120.0, "pricePerKwh": 11.90, "currency": "TRY", "status": "AVAILABLE"}""";

    static final String BAD_FILTER = """
            {"type": "about:blank", "title": "Invalid request parameter", "status": 400,
             "detail": "Invalid value 'TESLA' for parameter 'connectorType'. Allowed values: TYPE_2, CCS2, CHADEMO.",
             "instance": "/api/stations", "parameter": "connectorType"}""";

    static final String BAD_ID = """
            {"type": "about:blank", "title": "Invalid request parameter", "status": 400,
             "detail": "Parameter 'id' must be a positive integer.", "instance": "/api/stations/0", "parameter": "id"}""";

    static final String STATION_NOT_FOUND = """
            {"type": "about:blank", "title": "Resource not found", "status": 404,
             "detail": "Station with id 999 was not found.", "instance": "/api/stations/999"}""";

    static final String POINT_NOT_FOUND = """
            {"type": "about:blank", "title": "Resource not found", "status": 404,
             "detail": "Charging point with id 999 was not found.", "instance": "/api/charging-points/999"}""";
}
