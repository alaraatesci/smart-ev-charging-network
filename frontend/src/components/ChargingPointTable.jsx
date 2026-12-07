import { Link } from 'react-router'
import { AvailabilityState } from '../api/availability.js'
import { connectorLabel, formatPower, formatPricePerKwh } from '../lib/format.js'
import { buildReservationHandoffUrl } from '../lib/reservationHandoff.js'
import { AvailabilityCell } from './AvailabilityCell.jsx'
import { StatusBadge } from './StatusBadge.jsx'

/**
 * Charging points of one station.
 * @param availability { active, loading, results: Map } from useAvailability, or null
 * @param checkedIds   Set of point IDs that were sent to the availability check
 * @param timeWindow   valid window passed to the reservation handoff, or null
 */
export function ChargingPointTable({ points, availability, checkedIds, timeWindow }) {
  const showAvailability = Boolean(availability?.active)
  return (
    <table className="points">
      <thead>
        <tr>
          <th scope="col">Point</th>
          <th scope="col">Connector</th>
          <th scope="col">Power</th>
          <th scope="col">Price</th>
          <th scope="col">Operating status</th>
          {showAvailability && <th scope="col">Booking availability</th>}
          <th scope="col">
            <span className="visually-hidden">Action</span>
          </th>
        </tr>
      </thead>
      <tbody>
        {points.map((point) => {
          const result = availability?.results.get(point.id)
          const bookedInWindow = result?.state === AvailabilityState.UNAVAILABLE
          const canReserve = point.status === 'AVAILABLE' && !bookedInWindow
          return (
            <tr key={point.id} data-testid={`point-${point.id}`}>
              <td>#{point.id}</td>
              <td>{connectorLabel(point.connectorType)}</td>
              <td>{formatPower(point.powerKw)}</td>
              <td>{formatPricePerKwh(point.pricePerKwh, point.currency)}</td>
              <td>
                <StatusBadge status={point.status} />
              </td>
              {showAvailability && (
                <td>
                  <AvailabilityCell
                    point={point}
                    result={result}
                    loading={availability.loading}
                    checked={checkedIds?.has(point.id) ?? false}
                  />
                </td>
              )}
              <td>
                {canReserve ? (
                  <Link
                    className="button"
                    to={buildReservationHandoffUrl(point.id, timeWindow)}
                    aria-label={`Reserve charging point ${point.id}`}
                  >
                    Reserve
                  </Link>
                ) : (
                  <button
                    type="button"
                    className="button"
                    disabled
                    aria-label={`Reserve charging point ${point.id}`}
                    title={bookedInWindow ? 'Already booked in the selected time' : 'This point is out of order'}
                  >
                    Reserve
                  </button>
                )}
              </td>
            </tr>
          )
        })}
      </tbody>
    </table>
  )
}
