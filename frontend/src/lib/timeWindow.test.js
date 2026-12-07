import { describe, expect, it } from 'vitest'
import { isoToLocalInput, localInputToIso, parseTimeWindow, WindowStatus } from './timeWindow.js'

describe('parseTimeWindow', () => {
  it('is empty when no time is selected', () => {
    expect(parseTimeWindow('', null)).toEqual({ status: WindowStatus.EMPTY })
  })

  it('requires both start and end', () => {
    expect(parseTimeWindow('2026-12-10T09:00:00Z', '').status).toBe(WindowStatus.INCOMPLETE)
  })

  it('rejects start equal to or after end (end is exclusive)', () => {
    expect(parseTimeWindow('2026-12-10T10:00:00Z', '2026-12-10T10:00:00Z')).toMatchObject({
      status: WindowStatus.INVALID,
      error: 'The start time must be before the end time.',
    })
    expect(parseTimeWindow('2026-12-10T11:00:00Z', '2026-12-10T10:00:00Z').status).toBe(WindowStatus.INVALID)
  })

  it('rejects unparsable values', () => {
    expect(parseTimeWindow('yesterday', '2026-12-10T10:00:00Z').status).toBe(WindowStatus.INVALID)
  })

  it('normalizes a valid window to ISO UTC without milliseconds', () => {
    expect(parseTimeWindow('2026-12-10T09:00:00.000Z', '2026-12-10T10:30:00Z')).toEqual({
      status: WindowStatus.VALID,
      start: '2026-12-10T09:00:00Z',
      end: '2026-12-10T10:30:00Z',
    })
  })
})

describe('datetime-local conversion', () => {
  it('round-trips between input values and ISO UTC (TZ=UTC in tests)', () => {
    expect(localInputToIso('2026-12-10T09:00')).toBe('2026-12-10T09:00:00Z')
    expect(isoToLocalInput('2026-12-10T09:00:00Z')).toBe('2026-12-10T09:00')
    expect(localInputToIso('')).toBe('')
    expect(isoToLocalInput('not a date')).toBe('')
  })
})
