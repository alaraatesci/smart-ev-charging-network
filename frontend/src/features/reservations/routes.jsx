import { RequireAuth } from '../../shared/components/RequireAuth.jsx'
import LoginPage from './LoginPage.jsx'
import MyReservationsPage from './MyReservationsPage.jsx'
import NewReservationPage from './NewReservationPage.jsx'
import RegisterPage from './RegisterPage.jsx'

/**
 * Reservation, login and registration screens (Student 2's flows).
 * Handoff from the station screens: /reservations/new?chargingPointId=<id>[&start=<ISO UTC>&end=<ISO UTC>]
 * Handoff to charging (Student 3): /charging?reservationId=<id>
 */
export const reservationRoutes = [
  { path: 'login', element: <LoginPage /> },
  { path: 'register', element: <RegisterPage /> },
  { path: 'reservations/new', element: <RequireAuth><NewReservationPage /></RequireAuth> },
  { path: 'reservations', element: <RequireAuth><MyReservationsPage /></RequireAuth> },
]
