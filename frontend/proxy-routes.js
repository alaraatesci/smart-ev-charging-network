/**
 * Single source of truth for browser -> backend routing during local development.
 * Used by vite.config.js (dev proxy) and mirrored by nginx/default.conf.template (Docker Compose).
 *
 * ORDER MATTERS: the first matching rule wins. The exact Reservation availability route
 * `/api/charging-points/{id}/availability` must be listed BEFORE the broad Station prefix
 * `/api/charging-points`, otherwise availability checks would be sent to Station Service.
 */

export const DEFAULT_TARGETS = {
  station: 'http://localhost:8081',
  reservation: 'http://localhost:8082',
  charging: 'http://localhost:8083',
  billing: 'http://localhost:8084',
}

/** Each rule: `pattern` is matched against the request path + query string. */
export const ROUTE_RULES = [
  // Reservation Service (Student 2): date-based availability of a charging point.
  { service: 'reservation', pattern: '^/api/charging-points/[^/?#]+/availability/?(\\?.*)?$' },
  // Station Service (Student 1): charging point detail and station browsing.
  { service: 'station', pattern: '^/api/charging-points(/|\\?|$)' },
  { service: 'station', pattern: '^/api/stations(/|\\?|$)' },
  // Reservation Service (Student 2): reservations, registration and login / JWT issuance.
  { service: 'reservation', pattern: '^/api/reservations(/|\\?|$)' },
  { service: 'reservation', pattern: '^/api/auth(/|\\?|$)' },
  // Charging Service (Student 3): /api/charging/sessions/** (does not match /api/charging-points).
  { service: 'charging', pattern: '^/api/charging(/|\\?|$)' },
  // Billing Service (Student 3): /api/billing/bills/** (simulated payments).
  { service: 'billing', pattern: '^/api/billing(/|\\?|$)' },
]

export function resolveTargets(env = {}) {
  return {
    station: env.STATION_API_URL || DEFAULT_TARGETS.station,
    reservation: env.RESERVATION_API_URL || DEFAULT_TARGETS.reservation,
    charging: env.CHARGING_API_URL || DEFAULT_TARGETS.charging,
    billing: env.BILLING_API_URL || DEFAULT_TARGETS.billing,
  }
}

/** Returns the owning service name for a request URL, or null when no rule matches. */
export function matchService(url) {
  const rule = ROUTE_RULES.find(({ pattern }) => new RegExp(pattern).test(url))
  return rule ? rule.service : null
}

/** Builds the `server.proxy` object for Vite. Object key order preserves rule order. */
export function createViteProxy(env = {}) {
  const targets = resolveTargets(env)
  const proxy = {}
  for (const { service, pattern } of ROUTE_RULES) {
    proxy[pattern] = { target: targets[service], changeOrigin: true }
  }
  return proxy
}
