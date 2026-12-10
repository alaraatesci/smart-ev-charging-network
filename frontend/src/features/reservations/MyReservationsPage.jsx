import { useState } from 'react'
import { Link, useLocation } from 'react-router'
import { useApiData } from '../../shared/api/useApiData.js'
import { EmptyState, ErrorMessage, Loading } from '../../shared/components/StatusMessage.jsx'
import { formatDateTime, formatPrice } from '../../shared/format.js'
import { reservationApi } from './reservationApi.js'

/** Student 2's "My Reservations" and "History" sections, moved into the shared app. */
export default function MyReservationsPage() {
  const location = useLocation()
  const created = location.state?.created
  const { data, loading, error, reload } = useApiData((signal) => reservationApi.listMine(signal), 'mine')
  const [overrides, setOverrides] = useState({})
  const [actionError, setActionError] = useState(null)
  const [pendingId, setPendingId] = useState(null)

  const reservations = (data ?? [])
    .map((reservation) => overrides[reservation.id] ?? reservation)
    .sort((a, b) => new Date(b.startTime) - new Date(a.startTime))
  const active = reservations.filter((r) => r.status === 'ACTIVE')
  const history = reservations.filter((r) => r.status !== 'ACTIVE')

  async function cancel(id) {
    setPendingId(id)
    setActionError(null)
    try {
      const cancelled = await reservationApi.cancel(id)
      setOverrides((current) => ({ ...current, [id]: cancelled }))
    } catch (cancelError) {
      setActionError(cancelError)
    } finally {
      setPendingId(null)
    }
  }

  return (
    <div className="page">
      <div className="page-header">
        <h1>My reservations</h1>
        <Link to="/stations">Make a reservation</Link>
      </div>
      {created && (
        <p className="status status-success" role="status">
          Reservation #{created.id} created. Price locked at {formatPrice(created.pricePerKwh, created.currency)}.
        </p>
      )}
      <ErrorMessage error={error} onRetry={reload} />
      <ErrorMessage error={actionError} />
      {loading && !data && <Loading text="Loading reservations..." />}

      {data && (
        <>
          <h2>Upcoming and active</h2>
          {active.length === 0 ? (
            <EmptyState>No active reservations.</EmptyState>
          ) : (
            <ReservationTable reservations={active} renderAction={(r) => (
              <span className="row">
                {isCurrent(r) ? (
                  <Link className="button" to={`/charging?reservationId=${r.id}`}>Start charging</Link>
                ) : (
                  <span className="hint">Charging opens at the start time</span>
                )}
                <button type="button" className="button-secondary" onClick={() => cancel(r.id)}
                  disabled={pendingId === r.id} aria-label={`Cancel reservation ${r.id}`}>
                  {pendingId === r.id ? 'Cancelling...' : 'Cancel'}
                </button>
              </span>
            )} />
          )}
          <h2>History</h2>
          {history.length === 0 ? (
            <EmptyState>No reservation history yet.</EmptyState>
          ) : (
            <ReservationTable reservations={history} />
          )}
        </>
      )}
    </div>
  )
}

function isCurrent(reservation, now = Date.now()) {
  return new Date(reservation.startTime).getTime() <= now && now < new Date(reservation.endTime).getTime()
}

function ReservationTable({ reservations, renderAction }) {
  return (
    <div className="table-wrapper">
      <table>
        <thead>
          <tr>
            <th>Reservation</th>
            <th>Charging point</th>
            <th>Start</th>
            <th>End</th>
            <th className="number">Locked price</th>
            <th>Status</th>
            {renderAction && <th><span className="visually-hidden">Actions</span></th>}
          </tr>
        </thead>
        <tbody>
          {reservations.map((r) => (
            <tr key={r.id} data-testid={`reservation-${r.id}`}>
              <td>#{r.id}</td>
              <td>#{r.chargingPointId}</td>
              <td>{formatDateTime(r.startTime)}</td>
              <td>{formatDateTime(r.endTime)}</td>
              <td className="number">{formatPrice(r.pricePerKwh, r.currency)}</td>
              <td>
                <span className={`badge ${r.status === 'ACTIVE' ? 'badge-active' : r.status === 'CANCELLED' ? 'badge-cancelled' : 'badge-completed'}`}>
                  {r.status}
                </span>
              </td>
              {renderAction && <td>{renderAction(r)}</td>}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
