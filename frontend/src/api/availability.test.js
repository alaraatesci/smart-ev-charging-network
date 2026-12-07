import { describe, expect, it } from 'vitest'
import { AvailabilityState, checkAvailability, checkAvailabilityForPoints } from './availability.js'
import { jsonResponse, problemResponse, requestedPaths, stubFetch } from '../test/fixtures.js'

const WINDOW = { start: '2026-12-10T09:00:00Z', end: '2026-12-10T10:00:00Z' }

describe('checkAvailability (Reservation API contract)', () => {
  it('calls the exact availability route with ISO UTC start/end', async () => {
    const fetchMock = stubFetch(() => jsonResponse({ available: true }))
    await checkAvailability(2, WINDOW)
    const url = new URL(requestedPaths(fetchMock)[0], 'http://localhost')
    expect(url.pathname).toBe('/api/charging-points/2/availability')
    expect(url.searchParams.get('start')).toBe(WINDOW.start)
    expect(url.searchParams.get('end')).toBe(WINDOW.end)
  })

  it('maps {available: true} to AVAILABLE', async () => {
    stubFetch(() => jsonResponse({ available: true }))
    expect(await checkAvailability(1, WINDOW)).toEqual({ state: AvailabilityState.AVAILABLE })
  })

  it('maps {available: false} to UNAVAILABLE', async () => {
    stubFetch(() => jsonResponse({ available: false }))
    expect(await checkAvailability(1, WINDOW)).toEqual({ state: AvailabilityState.UNAVAILABLE })
  })

  it('maps an API error to UNKNOWN, not UNAVAILABLE', async () => {
    stubFetch(() => problemResponse(503, 'Service Unavailable', 'Reservation Service is down.'))
    const result = await checkAvailability(1, WINDOW)
    expect(result.state).toBe(AvailabilityState.UNKNOWN)
    expect(result.error).toBe('Reservation Service is down.')
  })

  it('maps a network error or malformed body to UNKNOWN', async () => {
    stubFetch(() => {
      throw new TypeError('Failed to fetch')
    })
    expect((await checkAvailability(1, WINDOW)).state).toBe(AvailabilityState.UNKNOWN)
    stubFetch(() => jsonResponse({ free: 'yes' }))
    expect((await checkAvailability(1, WINDOW)).state).toBe(AvailabilityState.UNKNOWN)
  })
})

describe('checkAvailabilityForPoints', () => {
  it('checks each unique point once and bounds parallel requests', async () => {
    let inFlight = 0
    let maxInFlight = 0
    const fetchMock = stubFetch(async (url) => {
      inFlight++
      maxInFlight = Math.max(maxInFlight, inFlight)
      await new Promise((resolve) => setTimeout(resolve, 5))
      inFlight--
      const id = Number(url.pathname.split('/')[3])
      return jsonResponse({ available: id % 2 === 0 })
    })
    const results = await checkAvailabilityForPoints([1, 2, 3, 4, 5, 6, 7, 8, 2, 2], WINDOW, { concurrency: 3 })
    expect(fetchMock).toHaveBeenCalledTimes(8)
    expect(maxInFlight).toBeLessThanOrEqual(3)
    expect(results.get(2).state).toBe(AvailabilityState.AVAILABLE)
    expect(results.get(3).state).toBe(AvailabilityState.UNAVAILABLE)
  })
})
