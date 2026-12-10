import { Navigate } from 'react-router'
import { RequireAuth } from '../../shared/components/RequireAuth.jsx'
import BillingHistoryPage from './BillingHistoryPage.jsx'

/** Billing screens (Student 3). The invoice of one session is shown on the charging session page. */
export const billingRoutes = [
  { path: 'billing', element: <Navigate to="/billing/history" replace /> },
  { path: 'billing/history', element: <RequireAuth><BillingHistoryPage /></RequireAuth> },
]
