import { CONNECTOR_TYPES, POINT_STATUSES } from './format.js'

export const FILTER_KEYS = ['location', 'connectorType', 'status', 'start', 'end', 'onlyBookable']

export function readFilters(searchParams) {
  const connectorType = searchParams.get('connectorType') || ''
  const status = searchParams.get('status') || ''
  return {
    location: searchParams.get('location') || '',
    connectorType: CONNECTOR_TYPES.includes(connectorType) ? connectorType : '',
    status: POINT_STATUSES.includes(status) ? status : '',
    start: searchParams.get('start') || '',
    end: searchParams.get('end') || '',
    onlyBookable: searchParams.get('onlyBookable') === 'true',
  }
}

export function toSearchParams(filters) {
  const params = new URLSearchParams()
  for (const key of FILTER_KEYS) {
    const value = filters[key]
    if (value === true) params.set(key, 'true')
    else if (typeof value === 'string' && value.trim() !== '') params.set(key, value.trim())
  }
  return params
}

/**
 * Points worth checking for date-based availability: physically operational and matching the
 * connector filter. Out-of-order points cannot be booked, so they are never sent to Reservation.
 */
export function bookableCandidates(points, { connectorType } = {}) {
  return points.filter(
    (point) => point.status === 'AVAILABLE' && (!connectorType || point.connectorType === connectorType),
  )
}
