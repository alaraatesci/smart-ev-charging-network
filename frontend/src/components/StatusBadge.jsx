import { statusLabel } from '../lib/format.js'

export function StatusBadge({ status }) {
  const modifier = status === 'AVAILABLE' ? 'ok' : 'bad'
  return <span className={`badge badge--${modifier}`}>{statusLabel(status)}</span>
}
