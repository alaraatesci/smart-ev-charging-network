import { checkAvailabilityForPoints } from '../api/availability.js'
import { WindowStatus } from '../lib/timeWindow.js'
import { useAsyncResource } from './useAsyncResource.js'

const EMPTY = new Map()

/**
 * Checks Reservation availability for the given charging point IDs when the window is valid.
 * Returns { results: Map<id, {state, error?}>, loading, active }.
 */
export function useAvailability(pointIds, timeWindow) {
  const active = timeWindow.status === WindowStatus.VALID && pointIds.length > 0
  const ids = [...new Set(pointIds)].sort((a, b) => a - b)
  const key = active ? `${timeWindow.start}|${timeWindow.end}|${ids.join(',')}` : null
  const { data, loading } = useAsyncResource(key, (signal) =>
    checkAvailabilityForPoints(ids, { start: timeWindow.start, end: timeWindow.end }, { signal }),
  )
  return { results: data ?? EMPTY, loading, active }
}
