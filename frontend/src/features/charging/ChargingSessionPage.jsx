import { useEffect, useRef, useState } from 'react'
import { Link, useNavigate, useParams, useSearchParams } from 'react-router'
import { ApiError, isAbortError } from '../../shared/api/httpClient.js'
import { ErrorMessage, Loading } from '../../shared/components/StatusMessage.jsx'
import { formatDateTime, formatDuration, formatEnergy, formatPrice } from '../../shared/format.js'
import { InvoiceStatus } from '../billing/InvoiceStatus.jsx'
import { chargingApi } from './chargingApi.js'
import { useElapsedSeconds } from './useElapsedSeconds.js'

/**
 * Routes:
 *   /charging?reservationId=42      opened from the Reservation screen (Student 2): start charging
 *   /charging/sessions/:sessionId   an existing session (active or completed)
 */
export default function ChargingSessionPage() {
  const { sessionId } = useParams()
  // A new key per session gives every route a fresh state (no state reset inside an effect).
  return <ChargingSession key={sessionId ?? 'new'} sessionId={sessionId} />
}

function ChargingSession({ sessionId }) {
  const [searchParams] = useSearchParams()
  const navigate = useNavigate()

  const [reservationId, setReservationId] = useState(searchParams.get('reservationId') ?? '')
  const [session, setSession] = useState(null)
  const [loading, setLoading] = useState(Boolean(sessionId))
  const [pendingAction, setPendingAction] = useState(null) // 'start' | 'stop' | null
  const [error, setError] = useState(null)
  const actionController = useRef(null)

  // Load the session when the URL contains a session ID.
  useEffect(() => {
    if (!sessionId) return undefined
    const controller = new AbortController()
    chargingApi.getSession(sessionId, controller.signal)
      .then((loaded) => {
        setSession(loaded)
        setLoading(false)
      })
      .catch((loadError) => {
        if (!isAbortError(loadError)) {
          setError(loadError)
          setLoading(false)
        }
      })
    return () => controller.abort()
  }, [sessionId])

  // Cancel a running start/stop request when the user leaves the page.
  useEffect(() => () => actionController.current?.abort(), [])

  async function runAction(name, request) {
    actionController.current?.abort()
    const controller = new AbortController()
    actionController.current = controller
    setPendingAction(name)
    setError(null)
    try {
      return await request(controller.signal)
    } catch (actionError) {
      if (!isAbortError(actionError)) setError(actionError)
      return null
    } finally {
      if (!controller.signal.aborted) setPendingAction(null)
    }
  }

  async function handleStart(event) {
    event.preventDefault()
    const id = Number(reservationId)
    if (!Number.isInteger(id) || id <= 0) {
      setError(new ApiError(400, { title: 'Invalid reservation', detail: 'Enter a positive reservation ID.' }))
      return
    }
    const started = await runAction('start', (signal) => chargingApi.startSession(id, signal))
    if (started) {
      setSession(started)
      navigate(`/charging/sessions/${started.id}`, { replace: true })
    }
  }

  async function handleStop() {
    const stopped = await runAction('stop', (signal) => chargingApi.stopSession(session.id, signal))
    if (stopped) setSession(stopped)
  }

  if (loading && !session) return <Loading text="Loading charging session..." />

  return (
    <div className="page">
      <h1>Charging</h1>
      <ErrorMessage error={error} />

      {!session && !sessionId && (
        <form className="card" onSubmit={handleStart}>
          <h2>Start charging</h2>
          <p className="hint">Charging can start only for your confirmed reservation during its reserved time.</p>
          <label htmlFor="reservationId">Reservation ID</label>
          <div className="row">
            <input
              id="reservationId"
              type="number"
              min="1"
              inputMode="numeric"
              value={reservationId}
              onChange={(event) => setReservationId(event.target.value)}
              disabled={pendingAction !== null}
              required
            />
            <button type="submit" disabled={pendingAction !== null || reservationId === ''}>
              {pendingAction === 'start' ? 'Starting...' : 'Start charging'}
            </button>
          </div>
        </form>
      )}

      {session && <SessionDetails session={session} pendingAction={pendingAction} onStop={handleStop} />}
      {session?.status === 'COMPLETED' && <InvoiceStatus sessionId={session.id} />}

      <p><Link to="/charging/history">Back to charging history</Link></p>
    </div>
  )
}

function SessionDetails({ session, pendingAction, onStop }) {
  const active = session.status === 'ACTIVE'
  const elapsed = useElapsedSeconds(session.startedAt, active)

  return (
    <section className="card">
      <h2>
        Session #{session.id}{' '}
        <span className={active ? 'badge badge-active' : 'badge badge-completed'}>{session.status}</span>
      </h2>
      <dl className="details">
        <dt>Reservation</dt>
        <dd>#{session.reservationId}</dd>
        <dt>Charging point</dt>
        <dd>#{session.chargingPointId}</dd>
        <dt>Started</dt>
        <dd>{formatDateTime(session.startedAt)}</dd>
        <dt>Price (locked at reservation)</dt>
        <dd>{formatPrice(session.pricePerKwh, session.currency)}</dd>
        {active ? (
          <>
            <dt>Elapsed</dt>
            <dd>{formatDuration(elapsed)}</dd>
          </>
        ) : (
          <>
            <dt>Ended</dt>
            <dd>{formatDateTime(session.endedAt)}</dd>
            <dt>Duration</dt>
            <dd>{formatDuration(session.durationSeconds)}</dd>
            <dt>Energy</dt>
            <dd className="amount">{formatEnergy(session.energyKwh)}</dd>
          </>
        )}
      </dl>
      {active && (
        <>
          <p className="hint">Energy is calculated when you stop charging.</p>
          <button type="button" className="button-danger" onClick={onStop} disabled={pendingAction !== null}>
            {pendingAction === 'stop' ? 'Stopping...' : 'Stop charging'}
          </button>
        </>
      )}
    </section>
  )
}
