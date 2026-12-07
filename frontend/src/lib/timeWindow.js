/**
 * Time-window helpers. The UI uses <input type="datetime-local"> (user's local time); URLs and APIs use
 * ISO 8601 UTC timestamps such as 2026-12-10T09:00:00Z. The interval is [start, end): end is exclusive.
 */

export const WindowStatus = Object.freeze({
  EMPTY: 'empty',
  INCOMPLETE: 'incomplete',
  INVALID: 'invalid',
  VALID: 'valid',
})

/** Converts a datetime-local value ("2026-12-10T12:00") to an ISO UTC string without milliseconds. */
export function localInputToIso(value) {
  if (!value) return ''
  const date = new Date(value)
  return Number.isNaN(date.getTime()) ? '' : toIsoSeconds(date)
}

/** Converts an ISO timestamp to a datetime-local input value in the user's time zone. */
export function isoToLocalInput(iso) {
  if (!iso) return ''
  const date = new Date(iso)
  if (Number.isNaN(date.getTime())) return ''
  const pad = (n) => String(n).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`
}

export function toIsoSeconds(date) {
  return date.toISOString().replace(/\.\d{3}Z$/, 'Z')
}

/** Validates a window given as ISO strings (e.g. from the URL). */
export function parseTimeWindow(start, end) {
  if (!start && !end) {
    return { status: WindowStatus.EMPTY }
  }
  if (!start || !end) {
    return { status: WindowStatus.INCOMPLETE, error: 'Select both a start and an end time to check availability.' }
  }
  const startDate = new Date(start)
  const endDate = new Date(end)
  if (Number.isNaN(startDate.getTime()) || Number.isNaN(endDate.getTime())) {
    return { status: WindowStatus.INVALID, error: 'The selected date or time is not valid.' }
  }
  if (startDate >= endDate) {
    return { status: WindowStatus.INVALID, error: 'The start time must be before the end time.' }
  }
  return { status: WindowStatus.VALID, start: toIsoSeconds(startDate), end: toIsoSeconds(endDate) }
}

export function formatWindow({ start, end }) {
  const fmt = new Intl.DateTimeFormat('en-GB', { dateStyle: 'medium', timeStyle: 'short' })
  return `${fmt.format(new Date(start))} – ${fmt.format(new Date(end))}`
}
