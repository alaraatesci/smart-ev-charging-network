import { useMemo, useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { listStations } from '../api/stations.js'
import { AvailabilityState } from '../api/availability.js'
import { AvailabilityNotice } from '../components/AvailabilityNotice.jsx'
import { ChargingPointTable } from '../components/ChargingPointTable.jsx'
import { EmptyState, ErrorState, LoadingState } from '../components/StateMessages.jsx'
import { TimeWindowFields } from '../components/TimeWindowFields.jsx'
import { useAsyncResource } from '../hooks/useAsyncResource.js'
import { useAvailability } from '../hooks/useAvailability.js'
import { CONNECTOR_TYPES, POINT_STATUSES, connectorLabel, statusLabel } from '../lib/format.js'
import { bookableCandidates, readFilters, toSearchParams } from '../lib/stationFilters.js'
import { isoToLocalInput, localInputToIso, parseTimeWindow, WindowStatus } from '../lib/timeWindow.js'

export default function StationListPage() {
  const [searchParams, setSearchParams] = useSearchParams()
  const filters = readFilters(searchParams)
  const timeWindow = parseTimeWindow(filters.start, filters.end)

  const stationQuery = { location: filters.location, connectorType: filters.connectorType, status: filters.status }
  const { data: stations, error, loading, reload } = useAsyncResource(JSON.stringify(stationQuery), (signal) =>
    listStations(stationQuery, { signal }),
  )

  const candidateIds = useMemo(
    () =>
      (stations ?? []).flatMap((station) =>
        bookableCandidates(station.chargingPoints, { connectorType: filters.connectorType }).map((p) => p.id),
      ),
    [stations, filters.connectorType],
  )
  const checkedIds = useMemo(() => new Set(candidateIds), [candidateIds])
  const availability = useAvailability(candidateIds, timeWindow)

  const visibleStations = useMemo(() => {
    if (!stations || !filters.onlyBookable || !availability.active || availability.loading) return stations
    // Keep stations with at least one point that is free OR could not be checked (unknown is not "booked").
    return stations.filter((station) =>
      station.chargingPoints.some((point) => {
        const result = availability.results.get(point.id)
        return result && result.state !== AvailabilityState.UNAVAILABLE
      }),
    )
  }, [stations, filters.onlyBookable, availability])

  const applyFilters = (next) => setSearchParams(toSearchParams(next))

  return (
    <section>
      <section className="hero-section" aria-label="Welcome">
        <div className="hero-content">
          <p className="eyebrow">SMART EV CHARGING NETWORK</p>
          <p className="hero-title">
            Charge your car.
            <br />
            <span>Simple. Fast. Smart.</span>
          </p>
          <p className="hero-text">
            Find available charging stations, reserve your charging point and manage your EV charging sessions easily.
          </p>
          <a className="button hero-cta" href="#filter-location">Find a charging point →</a>
        </div>
      </section>
      <h1>Charging stations</h1>
      <StationFilterForm key={searchParams.toString()} initial={filters} onApply={applyFilters} />
      <AvailabilityNotice timeWindow={timeWindow} availability={availability} />

      {loading && <LoadingState message="Loading stations…" />}
      {error && <ErrorState title="Stations could not be loaded" error={error} onRetry={reload} />}
      {visibleStations && visibleStations.length === 0 && (
        <EmptyState title="No stations match your filters.">Try a different location, connector or status.</EmptyState>
      )}
      {visibleStations && visibleStations.length > 0 && (
        <>
          <p className="muted" aria-live="polite">
            {visibleStations.length} station{visibleStations.length === 1 ? '' : 's'} found
          </p>
          <ul className="station-list">
            {visibleStations.map((station) => (
              <li key={station.id} className="card">
                <h2>
                  <Link to={{ pathname: `/stations/${station.id}`, search: searchParams.toString() }}>
                    {station.name}
                  </Link>
                </h2>
                <p className="address">{station.address}</p>
                <ChargingPointTable
                  points={station.chargingPoints}
                  availability={availability}
                  checkedIds={checkedIds}
                  timeWindow={timeWindow.status === WindowStatus.VALID ? timeWindow : null}
                />
              </li>
            ))}
          </ul>
        </>
      )}
    </section>
  )
}

/** Draft form state; applied to the URL on submit so filters are shareable and survive navigation. */
function StationFilterForm({ initial, onApply }) {
  const [draft, setDraft] = useState({
    ...initial,
    start: isoToLocalInput(initial.start),
    end: isoToLocalInput(initial.end),
  })
  const update = (patch) => setDraft((current) => ({ ...current, ...patch }))

  const submit = (event) => {
    event.preventDefault()
    onApply({ ...draft, start: localInputToIso(draft.start), end: localInputToIso(draft.end) })
  }
  const reset = () =>
    onApply({ location: '', connectorType: '', status: '', start: '', end: '', onlyBookable: false })

  return (
    <form className="filters card" onSubmit={submit} aria-label="Station filters">
      <label htmlFor="filter-location">
        Location
        <input
          id="filter-location"
          type="search"
          placeholder="e.g. Kadikoy or Ankara"
          maxLength={100}
          value={draft.location}
          onChange={(event) => update({ location: event.target.value })}
        />
      </label>
      <label htmlFor="filter-connector">
        Connector
        <select
          id="filter-connector"
          value={draft.connectorType}
          onChange={(event) => update({ connectorType: event.target.value })}
        >
          <option value="">Any connector</option>
          {CONNECTOR_TYPES.map((type) => (
            <option key={type} value={type}>
              {connectorLabel(type)}
            </option>
          ))}
        </select>
      </label>
      <label htmlFor="filter-status">
        Operating status
        <select id="filter-status" value={draft.status} onChange={(event) => update({ status: event.target.value })}>
          <option value="">Any status</option>
          {POINT_STATUSES.map((status) => (
            <option key={status} value={status}>
              {statusLabel(status)}
            </option>
          ))}
        </select>
      </label>
      <TimeWindowFields start={draft.start} end={draft.end} onChange={update} idPrefix="filter" />
      <label className="checkbox" htmlFor="filter-only-bookable">
        <input
          id="filter-only-bookable"
          type="checkbox"
          checked={draft.onlyBookable}
          onChange={(event) => update({ onlyBookable: event.target.checked })}
        />
        Only stations with a point free in the selected time
      </label>
      <div className="actions">
        <button type="submit" className="button">
          Search
        </button>
        <button type="button" className="button button--secondary" onClick={reset}>
          Clear filters
        </button>
      </div>
    </form>
  )
}
