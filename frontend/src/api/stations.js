import { apiGet } from './client.js'

/** Station Service (Student 1). Filters: location, connectorType, status (all optional). */
export function listStations({ location, connectorType, status } = {}, options = {}) {
  return apiGet('/api/stations', { ...options, params: { location, connectorType, status } })
}

export function getStation(id, options = {}) {
  return apiGet(`/api/stations/${encodeURIComponent(id)}`, options)
}

/** Physical status + current tariff. Reservation Service calls the same endpoint server-side. */
export function getChargingPoint(id, options = {}) {
  return apiGet(`/api/charging-points/${encodeURIComponent(id)}`, options)
}
