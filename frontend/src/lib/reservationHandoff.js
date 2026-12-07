/**
 * Handoff to Student 2's reservation flow (provisional route, confirm with the team):
 *   /reservations/new?chargingPointId=<id>[&start=<ISO UTC>&end=<ISO UTC>]
 * Reservation Service re-validates the point, checks conflicts and snapshots pricePerKwh/currency.
 */
export const RESERVATION_NEW_PATH = '/reservations/new'

export function buildReservationHandoffUrl(chargingPointId, window) {
  const params = new URLSearchParams({ chargingPointId: String(chargingPointId) })
  if (window?.start && window?.end) {
    params.set('start', window.start)
    params.set('end', window.end)
  }
  return `${RESERVATION_NEW_PATH}?${params.toString()}`
}
