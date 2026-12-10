import { useMemo, useState } from 'react'
import { Link, useParams, useSearchParams } from 'react-router'
import { getStation } from '../api/stations.js'
import { AvailabilityNotice } from '../components/AvailabilityNotice.jsx'
import { ChargingPointTable } from '../components/ChargingPointTable.jsx'
import { EmptyState, ErrorState, LoadingState } from '../components/StateMessages.jsx'
import { TimeWindowFields } from '../components/TimeWindowFields.jsx'
import { useAsyncResource } from '../hooks/useAsyncResource.js'
import { useAvailability } from '../hooks/useAvailability.js'
import { bookableCandidates } from '../lib/stationFilters.js'
import { isoToLocalInput, localInputToIso, parseTimeWindow, WindowStatus } from '../lib/timeWindow.js'

const POSITIVE_ID = /^[1-9]\d*$/

export default function StationDetailPage() {
  const { stationId } = useParams()
  const [searchParams, setSearchParams] = useSearchParams()
  const validId = POSITIVE_ID.test(stationId ?? '')
  const timeWindow = parseTimeWindow(searchParams.get('start'), searchParams.get('end'))

  const { data: station, error, loading, reload } = useAsyncResource(validId ? stationId : null, (signal) =>
    getStation(stationId, { signal }),
  )

  const candidateIds = useMemo(
    () => (station ? bookableCandidates(station.chargingPoints).map((p) => p.id) : []),
    [station],
  )
  const checkedIds = useMemo(() => new Set(candidateIds), [candidateIds])
  const availability = useAvailability(candidateIds, timeWindow)

  const applyWindow = ({ start, end }) => {
    const next = new URLSearchParams(searchParams)
    for (const [key, value] of Object.entries({ start, end })) {
      if (value) next.set(key, value)
      else next.delete(key)
    }
    setSearchParams(next)
  }

  const backLink = (
    <Link className="back-link" to={{ pathname: '/stations', search: searchParams.toString() }}>
      ← Back to stations
    </Link>
  )

  if (!validId) {
    return (
      <section>
        {backLink}
        <ErrorState title="Invalid station ID" error={{ detail: 'The station ID must be a positive number.' }} />
      </section>
    )
  }

  return (
    <section>
      {backLink}
      {loading && <LoadingState message="Loading station…" />}
      {error?.status === 404 && (
        <EmptyState title="Station not found.">The station may have been removed or the link is incorrect.</EmptyState>
      )}
      {error && error.status !== 404 && (
        <ErrorState title="Station could not be loaded" error={error} onRetry={reload} />
      )}
      {station && (
        <>
          <h1>{station.name}</h1>
          <p className="address">{station.address}</p>
          <p className="muted">
            Coordinates: {station.latitude.toFixed(4)}, {station.longitude.toFixed(4)} (static sample data)
          </p>
          <WindowForm
            key={`${searchParams.get('start')}|${searchParams.get('end')}`}
            start={searchParams.get('start')}
            end={searchParams.get('end')}
            onApply={applyWindow}
          />
          <AvailabilityNotice timeWindow={timeWindow} availability={availability} />
          <h2>Charging points</h2>
          {station.chargingPoints.length === 0 ? (
            <EmptyState title="This station has no charging points yet." />
          ) : (
            <ChargingPointTable
              points={station.chargingPoints}
              availability={availability}
              checkedIds={checkedIds}
              timeWindow={timeWindow.status === WindowStatus.VALID ? timeWindow : null}
            />
          )}
        </>
      )}
    </section>
  )
}

function WindowForm({ start, end, onApply }) {
  const [draft, setDraft] = useState({ start: isoToLocalInput(start), end: isoToLocalInput(end) })
  const submit = (event) => {
    event.preventDefault()
    onApply({ start: localInputToIso(draft.start), end: localInputToIso(draft.end) })
  }
  return (
    <form className="filters card" onSubmit={submit} aria-label="Booking time window">
      <TimeWindowFields start={draft.start} end={draft.end} onChange={setDraft} idPrefix="detail" />
      <div className="actions">
        <button type="submit" className="button">
          Check availability
        </button>
        <button type="button" className="button button--secondary" onClick={() => onApply({ start: '', end: '' })}>
          Clear time
        </button>
      </div>
    </form>
  )
}
