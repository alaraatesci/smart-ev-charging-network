import { AvailabilityState } from '../api/availability.js'
import { formatWindow, WindowStatus } from '../lib/timeWindow.js'

/** Explains the window state, the snapshot nature of the check, and Reservation API failures. */
export function AvailabilityNotice({ timeWindow, availability }) {
  if (timeWindow.status === WindowStatus.EMPTY) {
    return (
      <p className="hint">Select a start and end time to see which operational points are free for booking.</p>
    )
  }
  if (timeWindow.status !== WindowStatus.VALID) {
    return (
      <p className="state state--error" role="alert">
        {timeWindow.error}
      </p>
    )
  }
  const unknownCount = [...availability.results.values()].filter((r) => r.state === AvailabilityState.UNKNOWN).length
  return (
    <>
      <p className="hint">
        Booking availability for <strong>{formatWindow(timeWindow)}</strong> as of this lookup. The reservation
        service checks again when you submit a reservation.
      </p>
      {unknownCount > 0 && (
        <p className="state state--warn" role="alert">
          Availability could not be checked for {unknownCount} charging point{unknownCount > 1 ? 's' : ''}. The
          reservation service may be unavailable. “Unable to check” does not mean the point is booked.
        </p>
      )}
    </>
  )
}
