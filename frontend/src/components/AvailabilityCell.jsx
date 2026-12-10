import { AvailabilityState } from '../api/availability.js'

/** Date-based booking availability for one point (from Reservation Service), shown separately from physical status. */
export function AvailabilityCell({ point, result, loading, checked }) {
  if (point.status !== 'AVAILABLE') {
    return <span className="muted">Not bookable (out of order)</span>
  }
  if (!checked) {
    return <span className="muted">Not checked</span>
  }
  if (loading || !result) {
    return <span className="muted">Checking…</span>
  }
  if (result.state === AvailabilityState.AVAILABLE) {
    return <span className="badge badge--ok">Free in selected time</span>
  }
  if (result.state === AvailabilityState.UNAVAILABLE) {
    return <span className="badge badge--bad">Booked in selected time</span>
  }
  return (
    <span className="badge badge--warn" title={result.error}>
      Unable to check
    </span>
  )
}
