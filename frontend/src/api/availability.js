import { apiGet } from './client.js'
import { mapWithConcurrency } from '../lib/mapWithConcurrency.js'

/**
 * Date-based availability, OWNED BY RESERVATION SERVICE (Student 2).
 * Provisional contract: GET /api/charging-points/{id}/availability?start=<ISO UTC>&end=<ISO UTC>
 * -> {"available": true|false}. The interval end is exclusive.
 *
 * The result is a snapshot at lookup time; Reservation Service checks again when a reservation is submitted.
 */
export const AvailabilityState = Object.freeze({
  AVAILABLE: 'available',
  UNAVAILABLE: 'unavailable',
  UNKNOWN: 'unknown', // the check failed or returned an unexpected body; NOT the same as unavailable
})

export const MAX_PARALLEL_AVAILABILITY_REQUESTS = 4

export async function checkAvailability(chargingPointId, { start, end }, options = {}) {
  try {
    const body = await apiGet(`/api/charging-points/${encodeURIComponent(chargingPointId)}/availability`, {
      ...options,
      params: { start, end },
    })
    if (typeof body?.available !== 'boolean') {
      return { state: AvailabilityState.UNKNOWN, error: 'Unexpected response from the availability service.' }
    }
    return { state: body.available ? AvailabilityState.AVAILABLE : AvailabilityState.UNAVAILABLE }
  } catch (error) {
    if (options.signal?.aborted) {
      throw error
    }
    return { state: AvailabilityState.UNKNOWN, error: error.message || 'Availability could not be checked.' }
  }
}

/** Checks several points with at most `concurrency` requests in flight. Returns Map<id, result>. */
export async function checkAvailabilityForPoints(
  chargingPointIds,
  window,
  { concurrency = MAX_PARALLEL_AVAILABILITY_REQUESTS, signal } = {},
) {
  const uniqueIds = [...new Set(chargingPointIds)]
  const results = await mapWithConcurrency(uniqueIds, concurrency, (id) =>
    checkAvailability(id, window, { signal }),
  )
  return new Map(uniqueIds.map((id, index) => [id, results[index]]))
}
