import { RequireAuth } from '../../shared/components/RequireAuth.jsx'
import ChargingHistoryPage from './ChargingHistoryPage.jsx'
import ChargingSessionPage from './ChargingSessionPage.jsx'

/** Charging screens (Student 3). Opened from My reservations with /charging?reservationId=<id>. */
export const chargingRoutes = [
  { path: 'charging', element: <RequireAuth><ChargingSessionPage /></RequireAuth> },
  { path: 'charging/sessions/:sessionId', element: <RequireAuth><ChargingSessionPage /></RequireAuth> },
  { path: 'charging/history', element: <RequireAuth><ChargingHistoryPage /></RequireAuth> },
]
