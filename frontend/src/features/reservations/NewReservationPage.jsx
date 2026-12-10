import { useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router'
import { getChargingPoint } from '../../api/stations.js'
import { useAsyncResource } from '../../hooks/useAsyncResource.js'
import { connectorLabel, formatPower, formatPricePerKwh } from '../../lib/format.js'
import { isoToLocalInput, localInputToIso, parseTimeWindow, WindowStatus } from '../../lib/timeWindow.js'
import { ErrorMessage, Loading } from '../../shared/components/StatusMessage.jsx'
import { reservationApi } from './reservationApi.js'

const POSITIVE_ID = /^[1-9]\d*$/

/**
 * Opened by the Reserve button on the station screens:
 *   /reservations/new?chargingPointId=2&start=<ISO UTC>&end=<ISO UTC>
 * Shows the point's current tariff (Station Service). Reservation Service re-checks the point,
 * prevents conflicts and snapshots pricePerKwh/currency when the reservation is created.
 */
export default function NewReservationPage() {
  const [params] = useSearchParams()
  const navigate = useNavigate()
  const pointId = params.get('chargingPointId') ?? ''
  const validPoint = POSITIVE_ID.test(pointId)
  const [start, setStart] = useState(isoToLocalInput(params.get('start')))
  const [end, setEnd] = useState(isoToLocalInput(params.get('end')))
  const [pending, setPending] = useState(false)
  const [error, setError] = useState(null)

  const { data: point, error: pointError, loading } = useAsyncResource(validPoint ? pointId : null, (signal) =>
    getChargingPoint(pointId, { signal }),
  )

  async function submit(event) {
    event.preventDefault()
    const window = parseTimeWindow(localInputToIso(start), localInputToIso(end))
    if (window.status !== WindowStatus.VALID) {
      setError({ message: window.error || 'Select a start and an end time.' })
      return
    }
    setPending(true)
    setError(null)
    try {
      const created = await reservationApi.create({
        chargingPointId: Number(pointId),
        startTime: window.start,
        endTime: window.end,
      })
      navigate('/reservations', { state: { created } })
    } catch (createError) {
      setError(createError)
      setPending(false)
    }
  }

  if (!validPoint) {
    return (
      <div className="page">
        <h1>New reservation</h1>
        <p className="status status-warning">
          Choose a charging point first. <Link to="/stations">Browse charging stations</Link>
        </p>
      </div>
    )
  }

  const outOfOrder = point?.status === 'OUT_OF_ORDER'
  return (
    <div className="page">
      <h1>New reservation</h1>
      {loading && <Loading text="Loading charging point..." />}
      {pointError && (
        <ErrorMessage error={{ message: pointError.detail || pointError.message, problem: { title: 'Charging point could not be loaded' } }} />
      )}
      {point && (
        <section className="card" aria-label="Charging point">
          <h2>{point.stationName}</h2>
          <dl className="details">
            <dt>Charging point</dt>
            <dd data-testid="reservation-point">#{point.id}</dd>
            <dt>Connector</dt>
            <dd>{connectorLabel(point.connectorType)}</dd>
            <dt>Power</dt>
            <dd>{formatPower(point.powerKw)}</dd>
            <dt>Current price</dt>
            <dd className="amount">{formatPricePerKwh(point.pricePerKwh, point.currency)}</dd>
          </dl>
          <p className="hint">This price is locked for your reservation when you confirm it.</p>
          {outOfOrder && <p className="status status-error">This charging point is out of order and cannot be reserved.</p>}
        </section>
      )}
      {point && !outOfOrder && (
        <form className="card" onSubmit={submit} aria-label="Reservation time">
          <ErrorMessage error={error} />
          <label htmlFor="reservation-start">Start</label>
          <input id="reservation-start" type="datetime-local" value={start}
            onChange={(event) => setStart(event.target.value)} required />
          <label htmlFor="reservation-end">End</label>
          <input id="reservation-end" type="datetime-local" value={end}
            onChange={(event) => setEnd(event.target.value)} required />
          <div className="row">
            <button type="submit" disabled={pending}>{pending ? 'Reserving...' : 'Confirm reservation'}</button>
            <Link to={`/stations/${point.stationId}`}>Back to station</Link>
          </div>
        </form>
      )}
    </div>
  )
}
