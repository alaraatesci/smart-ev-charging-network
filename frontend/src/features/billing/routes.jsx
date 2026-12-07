import { IntegrationPlaceholder } from '../../components/IntegrationPlaceholder.jsx'

/**
 * STUDENT 3 INTEGRATION POINT - Billing history.
 * Calls go through the shared client (src/api/client.js) to /api/bills/** (proxied to :8084).
 */
export const billingRoutes = [
  { path: 'billing', element: <IntegrationPlaceholder title="Billing history" owner="Student 3 (Billing Service)" /> },
]
