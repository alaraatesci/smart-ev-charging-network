#!/usr/bin/env node
/**
 * LOCAL DEMO / TEST STUB ONLY - NOT Reservation Service.
 *
 * Simulates Student 2's provisional availability contract so the station screens can be demonstrated
 * before Reservation Service exists:
 *   GET /api/charging-points/{id}/availability?start=<ISO UTC>&end=<ISO UTC>  ->  {"available": boolean}
 *
 * Deterministic rule: a point is "booked" when (id + UTC start hour) is divisible by 3, otherwise free.
 * STUB_MODE=error makes every availability call return 503 (to demo the "Unable to check" state).
 *
 * Run explicitly:  npm --prefix frontend run stub:reservation      (port 8082 by default)
 *              or  docker compose --profile reservation-stub up      (see docker-compose.yml)
 */
import { createServer } from 'node:http'
import { pathToFileURL } from 'node:url'

const AVAILABILITY_PATH = /^\/api\/charging-points\/(\d+)\/availability\/?$/

function send(res, status, body, contentType = 'application/json') {
  res.writeHead(status, { 'Content-Type': contentType, 'X-Stub': 'reservation-availability' })
  res.end(JSON.stringify(body))
}

function problem(res, status, title, detail, instance) {
  send(res, status, { type: 'about:blank', title, status, detail, instance }, 'application/problem+json')
}

export function createReservationStub({ mode = process.env.STUB_MODE || 'normal' } = {}) {
  return createServer((req, res) => {
    const url = new URL(req.url, 'http://stub')
    if (req.method === 'GET' && url.pathname === '/health') {
      return send(res, 200, { status: 'UP', stub: true })
    }
    const match = url.pathname.match(AVAILABILITY_PATH)
    if (req.method !== 'GET' || !match) {
      return problem(res, 404, 'Not Found', 'This stub only serves the availability route.', url.pathname)
    }
    if (mode === 'error') {
      return problem(res, 503, 'Service Unavailable', 'Reservation availability stub is in error mode.', url.pathname)
    }
    const start = new Date(url.searchParams.get('start'))
    const end = new Date(url.searchParams.get('end'))
    if (Number.isNaN(start.getTime()) || Number.isNaN(end.getTime())) {
      return problem(res, 400, 'Invalid request parameter',
        "Parameters 'start' and 'end' must be ISO 8601 UTC timestamps.", url.pathname)
    }
    if (start >= end) {
      return problem(res, 400, 'Invalid request parameter', "'start' must be before 'end'.", url.pathname)
    }
    const id = Number(match[1])
    send(res, 200, { available: (id + start.getUTCHours()) % 3 !== 0 })
  })
}

if (import.meta.url === pathToFileURL(process.argv[1]).href) {
  const port = Number(process.env.PORT || process.env.RESERVATION_STUB_PORT || 8082)
  createReservationStub().listen(port, () => {
    console.log(`[stub] Reservation availability stub listening on http://localhost:${port} (mode=${process.env.STUB_MODE || 'normal'})`)
  })
}
