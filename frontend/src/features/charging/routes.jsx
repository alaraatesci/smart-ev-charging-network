import { IntegrationPlaceholder } from '../../components/IntegrationPlaceholder.jsx'

/**
 * STUDENT 3 INTEGRATION POINT - Charging screen and charging history.
 * Calls go through the shared client (src/api/client.js) to /api/charging-sessions/** (proxied to :8083).
 */
export const chargingRoutes = [
  {
    path: 'charging',
    element: <IntegrationPlaceholder title="Charging sessions" owner="Student 3 (Charging Service)" />,
  },
]
