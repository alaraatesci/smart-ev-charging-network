import { Link } from 'react-router'
import { useApiData } from '../../shared/api/useApiData.js'
import { EmptyState, ErrorMessage, Loading } from '../../shared/components/StatusMessage.jsx'
import { formatDateTime, formatDuration, formatEnergy } from '../../shared/format.js'
import { chargingApi } from './chargingApi.js'

export default function ChargingHistoryPage() {
  const { data: sessions, loading, error, reload } = useApiData((signal) => chargingApi.listSessions(signal), 'sessions')

  return (
    <div className="page">
      <div className="page-header">
        <h1>Charging history</h1>
        <button type="button" className="button-secondary" onClick={reload} disabled={loading}>
          {loading ? 'Refreshing...' : 'Refresh'}
        </button>
      </div>
      <ErrorMessage error={error} onRetry={reload} />
      {loading && !sessions && <Loading text="Loading charging sessions..." />}
      {sessions && sessions.length === 0 && <EmptyState>You have no charging sessions yet.</EmptyState>}
      {sessions && sessions.length > 0 && (
        <div className="table-wrapper">
          <table>
            <thead>
              <tr>
                <th>Session</th>
                <th>Reservation</th>
                <th>Started</th>
                <th>Ended</th>
                <th>Duration</th>
                <th className="number">Energy</th>
                <th>Status</th>
              </tr>
            </thead>
            <tbody>
              {sessions.map((session) => (
                <tr key={session.id}>
                  <td><Link to={`/charging/sessions/${session.id}`}>#{session.id}</Link></td>
                  <td>#{session.reservationId}</td>
                  <td>{formatDateTime(session.startedAt)}</td>
                  <td>{formatDateTime(session.endedAt)}</td>
                  <td>{formatDuration(session.durationSeconds)}</td>
                  <td className="number">{formatEnergy(session.energyKwh)}</td>
                  <td>
                    <span className={session.status === 'ACTIVE' ? 'badge badge-active' : 'badge badge-completed'}>
                      {session.status}
                    </span>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  )
}
