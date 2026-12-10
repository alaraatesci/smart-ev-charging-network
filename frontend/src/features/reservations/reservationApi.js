import { apiRequest } from '../../shared/api/httpClient.js'

// Reservation Service (Student 2), reached through the /api/auth and /api/reservations proxy routes.
export const reservationApi = {
  register: (email, password, signal) =>
    apiRequest('/api/auth/register', { method: 'POST', body: { email, password }, signal, auth: false }),
  /** -> { accessToken, tokenType, userId, email, expiresAt } */
  login: (email, password, signal) =>
    apiRequest('/api/auth/login', { method: 'POST', body: { email, password }, signal, auth: false }),
  listMine: (signal) => apiRequest('/api/reservations/user', { signal }),
  get: (id, signal) => apiRequest(`/api/reservations/${encodeURIComponent(id)}`, { signal }),
  /** startTime/endTime: ISO 8601 UTC. Price and currency are snapshotted by the service. */
  create: ({ chargingPointId, startTime, endTime }, signal) =>
    apiRequest('/api/reservations', { method: 'POST', body: { chargingPointId, startTime, endTime }, signal }),
  cancel: (id, signal) => apiRequest(`/api/reservations/${encodeURIComponent(id)}/cancel`, { method: 'PUT', signal }),
}
