import { Navigate, Route, Routes } from 'react-router'
import { Layout } from './components/Layout.jsx'
import { billingRoutes } from './features/billing/routes.jsx'
import { chargingRoutes } from './features/charging/routes.jsx'
import { reservationRoutes } from './features/reservations/routes.jsx'
import NotFoundPage from './pages/NotFoundPage.jsx'
import StationDetailPage from './pages/StationDetailPage.jsx'
import StationListPage from './pages/StationListPage.jsx'

/** Route table. Teams add routes in src/features/<team>/routes.jsx, not here. */
const teamRoutes = [...reservationRoutes, ...chargingRoutes, ...billingRoutes]

export default function App() {
  return (
    <Routes>
      <Route element={<Layout />}>
        <Route index element={<Navigate to="/stations" replace />} />
        <Route path="stations" element={<StationListPage />} />
        <Route path="stations/:stationId" element={<StationDetailPage />} />
        {teamRoutes.map((route) => (
          <Route key={route.path} path={route.path} element={route.element} />
        ))}
        <Route path="*" element={<NotFoundPage />} />
      </Route>
    </Routes>
  )
}
