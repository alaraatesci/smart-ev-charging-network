-- Static sample dataset (fictional stations in Istanbul / Ankara / Izmir). Applied once by Flyway on
-- every fresh database, so IDs are deterministic: stations 1..6, charging points 1..14.
-- Coordinates are static sample data; no live GPS integration.
INSERT INTO station (id, name, address, latitude, longitude) VALUES
    (1, 'Kadikoy Moda Charging Hub',     'Moda Cd. No:12, Kadikoy, Istanbul',              40.9876, 29.0259),
    (2, 'Atasehir Business Park',        'Barbaros Mah. Begonya Sk. No:3, Atasehir, Istanbul', 40.9923, 29.1244),
    (3, 'Yeditepe University Campus',    '26 Agustos Yerlesimi, Atasehir, Istanbul',       40.9718, 29.1525),
    (4, 'Besiktas Seaside Parking',      'Ciragan Cd. No:40, Besiktas, Istanbul',          41.0430, 29.0090),
    (5, 'Ankara Kizilay Center',         'Ataturk Blv. No:101, Cankaya, Ankara',           39.9208, 32.8541),
    (6, 'Izmir Alsancak Station',        'Kibris Sehitleri Cd. No:55, Konak, Izmir',       38.4370, 27.1428);

INSERT INTO charging_point (id, station_id, connector_type, power_kw, price_per_kwh, currency, status) VALUES
    (1,  1, 'TYPE_2',  22.0,  7.50, 'TRY', 'AVAILABLE'),
    (2,  1, 'CCS2',   120.0, 11.90, 'TRY', 'AVAILABLE'),
    (3,  1, 'CHADEMO', 50.0,  9.80, 'TRY', 'OUT_OF_ORDER'),
    (4,  2, 'CCS2',   180.0, 12.50, 'TRY', 'AVAILABLE'),
    (5,  2, 'CCS2',   180.0, 12.50, 'TRY', 'OUT_OF_ORDER'),
    (6,  2, 'TYPE_2',  11.0,  6.90, 'TRY', 'AVAILABLE'),
    (7,  3, 'TYPE_2',  22.0,  6.50, 'TRY', 'AVAILABLE'),
    (8,  3, 'TYPE_2',  22.0,  6.50, 'TRY', 'AVAILABLE'),
    (9,  4, 'CHADEMO', 50.0,  9.90, 'TRY', 'AVAILABLE'),
    (10, 4, 'CCS2',    60.0, 10.40, 'TRY', 'OUT_OF_ORDER'),
    (11, 5, 'CCS2',   150.0, 11.20, 'TRY', 'AVAILABLE'),
    (12, 5, 'TYPE_2',  22.0,  7.20, 'TRY', 'OUT_OF_ORDER'),
    (13, 6, 'TYPE_2',   7.4,  6.20, 'TRY', 'AVAILABLE'),
    (14, 6, 'CHADEMO', 50.0,  9.60, 'TRY', 'OUT_OF_ORDER');

-- Explicit IDs were inserted above; move the identity sequences past them.
ALTER TABLE station ALTER COLUMN id RESTART WITH 100;
ALTER TABLE charging_point ALTER COLUMN id RESTART WITH 100;
