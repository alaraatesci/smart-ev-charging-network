import { useSearchParams } from 'react-router'
import { IntegrationPlaceholder } from '../../components/IntegrationPlaceholder.jsx'

/** Shows the handoff parameters received from the Reserve button. Student 2 replaces this page. */
export default function NewReservationPlaceholder() {
  const [params] = useSearchParams()
  return (
    <IntegrationPlaceholder title="New reservation" owner="Student 2 (Reservation Service)">
      <p>Received from the station screen:</p>
      <dl className="handoff">
        <dt>chargingPointId</dt>
        <dd data-testid="handoff-point">{params.get('chargingPointId') || '—'}</dd>
        <dt>start</dt>
        <dd data-testid="handoff-start">{params.get('start') || '— (not selected)'}</dd>
        <dt>end</dt>
        <dd data-testid="handoff-end">{params.get('end') || '— (not selected)'}</dd>
      </dl>
    </IntegrationPlaceholder>
  )
}
