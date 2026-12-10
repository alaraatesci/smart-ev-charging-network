import { vi } from 'vitest'

export const STATIONS = [
  {
    id: 1,
    name: 'Kadikoy Moda Charging Hub',
    address: 'Moda Cd. No:12, Kadikoy, Istanbul',
    latitude: 40.9876,
    longitude: 29.0259,
    chargingPoints: [
      { id: 1, stationId: 1, stationName: 'Kadikoy Moda Charging Hub', connectorType: 'TYPE_2', powerKw: 22.0, pricePerKwh: 7.5, currency: 'TRY', status: 'AVAILABLE' },
      { id: 2, stationId: 1, stationName: 'Kadikoy Moda Charging Hub', connectorType: 'CCS2', powerKw: 120.0, pricePerKwh: 11.9, currency: 'TRY', status: 'AVAILABLE' },
      { id: 3, stationId: 1, stationName: 'Kadikoy Moda Charging Hub', connectorType: 'CHADEMO', powerKw: 50.0, pricePerKwh: 9.8, currency: 'TRY', status: 'OUT_OF_ORDER' },
    ],
  },
  {
    id: 4,
    name: 'Besiktas Seaside Parking',
    address: 'Ciragan Cd. No:40, Besiktas, Istanbul',
    latitude: 41.043,
    longitude: 29.009,
    chargingPoints: [
      { id: 9, stationId: 4, stationName: 'Besiktas Seaside Parking', connectorType: 'CHADEMO', powerKw: 50.0, pricePerKwh: 9.9, currency: 'TRY', status: 'AVAILABLE' },
    ],
  },
]

export function jsonResponse(body, status = 200, contentType = 'application/json') {
  return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': contentType } })
}

export function problemResponse(status, title, detail) {
  return jsonResponse({ type: 'about:blank', title, status, detail }, status, 'application/problem+json')
}

/**
 * Installs a fetch stub. `handler(url: URL)` returns a Response (or throws to simulate a network error).
 * Returns the vi.fn so tests can inspect calls.
 */
export function stubFetch(handler) {
  const fn = vi.fn(async (input) => handler(new URL(input, 'http://localhost')))
  vi.stubGlobal('fetch', fn)
  return fn
}

export function requestedPaths(fetchMock) {
  return fetchMock.mock.calls.map(([input]) => String(input))
}
