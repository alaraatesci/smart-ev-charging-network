/**
 * Starts the REAL Vite dev server with recording stub backends and verifies that each request reaches the
 * right service. Most importantly: /api/charging-points/{id}/availability -> Reservation, while
 * /api/charging-points/{id} -> Station (a broad prefix match must not misroute either).
 *
 * Usage: npm run verify:proxy        (exit code 0 = all routes correct)
 */
import { createServer as createHttpServer } from 'node:http'
import { createServer as createViteServer } from 'vite'
import { createReservationStub } from '../../dev-stubs/reservation-availability-stub.mjs'

function recordingStub(name) {
  const hits = []
  const server = createHttpServer((req, res) => {
    hits.push(req.url)
    res.writeHead(200, { 'Content-Type': 'application/json' })
    res.end(JSON.stringify({ servedBy: name, url: req.url }))
  })
  return { server, hits }
}

const listen = (server) =>
  new Promise((resolve) => server.listen(0, '127.0.0.1', () => resolve(server.address().port)))

const station = recordingStub('station')
const charging = recordingStub('charging')
const billing = recordingStub('billing')
const reservation = createReservationStub({ mode: 'normal' })
const reservationDown = createReservationStub({ mode: 'error' })

const ports = {
  station: await listen(station.server),
  charging: await listen(charging.server),
  billing: await listen(billing.server),
  reservation: await listen(reservation),
  reservationDown: await listen(reservationDown),
}

async function startVite(reservationPort) {
  Object.assign(process.env, {
    STATION_API_URL: `http://127.0.0.1:${ports.station}`,
    RESERVATION_API_URL: `http://127.0.0.1:${reservationPort}`,
    CHARGING_API_URL: `http://127.0.0.1:${ports.charging}`,
    BILLING_API_URL: `http://127.0.0.1:${ports.billing}`,
  })
  const vite = await createViteServer({ configFile: new URL('../vite.config.js', import.meta.url).pathname,
    server: { port: 0, strictPort: false }, logLevel: 'silent' })
  await vite.listen()
  return vite
}

let failures = 0
function check(label, condition, info = '') {
  console.log(`${condition ? 'PASS' : 'FAIL'}  ${label}${info ? `  (${info})` : ''}`)
  if (!condition) failures++
}

const WINDOW = 'start=2026-12-10T09:00:00Z&end=2026-12-10T10:00:00Z'
let vite = await startVite(ports.reservation)
let base = vite.resolvedUrls.local[0].replace(/\/$/, '')

// Point detail -> Station
let res = await fetch(`${base}/api/charging-points/2`)
check('GET /api/charging-points/2 -> Station', (await res.json()).servedBy === 'station')
// Station list with filters -> Station
res = await fetch(`${base}/api/stations?location=kadikoy&connectorType=CCS2`)
check('GET /api/stations?... -> Station', (await res.json()).servedBy === 'station')
res = await fetch(`${base}/api/stations/1`)
check('GET /api/stations/1 -> Station', (await res.json()).servedBy === 'station')
// Availability -> Reservation (available / unavailable per stub rule: (id + 9) % 3)
res = await fetch(`${base}/api/charging-points/2/availability?${WINDOW}`)
let body = await res.json()
check('GET /api/charging-points/2/availability -> Reservation (available)',
  res.headers.get('x-stub') === 'reservation-availability' && body.available === true, JSON.stringify(body))
res = await fetch(`${base}/api/charging-points/3/availability?${WINDOW}`)
body = await res.json()
check('GET /api/charging-points/3/availability -> Reservation (unavailable)',
  res.headers.get('x-stub') === 'reservation-availability' && body.available === false, JSON.stringify(body))
check('Station stub never received an availability request', !station.hits.some((u) => u.includes('/availability')),
  station.hits.join(', '))
// Other teams' prefixes
res = await fetch(`${base}/api/charging/sessions/1`)
check('GET /api/charging/sessions/1 -> Charging', (await res.json()).servedBy === 'charging')
res = await fetch(`${base}/api/billing/bills`)
check('GET /api/billing/bills -> Billing', (await res.json()).servedBy === 'billing')
await vite.close()

// Reservation API error state (stub in error mode)
vite = await startVite(ports.reservationDown)
base = vite.resolvedUrls.local[0].replace(/\/$/, '')
res = await fetch(`${base}/api/charging-points/2/availability?${WINDOW}`)
check('Reservation error is passed through as 503 problem+json', res.status === 503 &&
  (res.headers.get('content-type') || '').includes('application/problem+json'), `status ${res.status}`)
res = await fetch(`${base}/api/charging-points/2`)
check('Point detail still routes to Station while Reservation fails', (await res.json()).servedBy === 'station')
await vite.close()

// Reservation not running at all
vite = await startVite(1) // nothing listens on port 1
base = vite.resolvedUrls.local[0].replace(/\/$/, '')
res = await fetch(`${base}/api/charging-points/2/availability?${WINDOW}`)
check('Reservation down -> proxy returns an error status (UI shows "Unable to check")', res.status >= 500,
  `status ${res.status}`)
await vite.close()

for (const s of [station.server, charging.server, billing.server, reservation, reservationDown]) s.close()
console.log(failures === 0 ? '\nAll proxy routing checks passed.' : `\n${failures} proxy routing check(s) FAILED.`)
process.exit(failures === 0 ? 0 : 1)
