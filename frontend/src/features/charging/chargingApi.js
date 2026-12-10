import { apiRequest } from '../../shared/api/httpClient.js'

// Charging Service, reached through the /api/charging proxy route.
export const chargingApi = {
  startSession: (reservationId, signal) =>
    apiRequest('/api/charging/sessions', { method: 'POST', body: { reservationId }, signal }),
  stopSession: (sessionId, signal) =>
    apiRequest(`/api/charging/sessions/${sessionId}/stop`, { method: 'POST', signal }),
  getSession: (sessionId, signal) => apiRequest(`/api/charging/sessions/${sessionId}`, { signal }),
  listSessions: (signal) => apiRequest('/api/charging/sessions', { signal }),
}
