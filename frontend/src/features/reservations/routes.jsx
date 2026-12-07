import { IntegrationPlaceholder } from '../../components/IntegrationPlaceholder.jsx'
import NewReservationPlaceholder from './NewReservationPlaceholder.jsx'

/**
 * STUDENT 2 INTEGRATION POINT - Reservation screens, login and JWT issuance.
 * Replace the placeholder elements with the real pages. Keep the paths, or update
 * src/lib/reservationHandoff.js (Reserve button) and the docs if they change.
 *
 * Handoff contract: /reservations/new?chargingPointId=<id>[&start=<ISO UTC>&end=<ISO UTC>]
 * After login call `useAuth().signIn({ token, user })`; the shared API client then sends
 * `Authorization: Bearer <token>` on every request.
 */
export const reservationRoutes = [
  { path: 'reservations/new', element: <NewReservationPlaceholder /> },
  {
    path: 'reservations',
    element: <IntegrationPlaceholder title="My reservations" owner="Student 2 (Reservation Service)" />,
  },
  { path: 'login', element: <IntegrationPlaceholder title="Sign in" owner="Student 2 (login and JWT issuance)" /> },
]
