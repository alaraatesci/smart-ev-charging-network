import { describe, expect, it } from 'vitest'
import { createViteProxy, matchService, ROUTE_RULES } from '../proxy-routes.js'

describe('API routing table', () => {
  it.each([
    ['/api/charging-points/2/availability?start=2026-12-10T09:00:00Z&end=2026-12-10T10:00:00Z', 'reservation'],
    ['/api/charging-points/2/availability', 'reservation'],
    ['/api/charging-points/2', 'station'],
    ['/api/charging-points/2?x=1', 'station'],
    ['/api/charging-points/2/availability-history', 'station'],
    ['/api/stations', 'station'],
    ['/api/stations?location=kadikoy', 'station'],
    ['/api/stations/1', 'station'],
    ['/api/reservations/5', 'reservation'],
    ['/api/auth/login', 'reservation'],
    ['/api/auth/register', 'reservation'],
    ['/api/charging/sessions/7/stop', 'charging'],
    ['/api/charging/sessions', 'charging'],
    ['/api/billing/bills?sessionId=7', 'billing'],
    ['/api/billing/bills/3', 'billing'],
  ])('%s -> %s', (url, service) => {
    expect(matchService(url)).toBe(service)
  })

  it('does not match unrelated paths with shared prefixes', () => {
    expect(matchService('/api/stationsX')).toBeNull()
    expect(matchService('/stations')).toBeNull()
    expect(matchService('/api/chargingX')).toBeNull()
    expect(matchService('/api/billingX')).toBeNull()
  })

  it('lists the availability rule before the broad charging-point rule', () => {
    const availabilityIndex = ROUTE_RULES.findIndex((r) => r.pattern.includes('availability'))
    const pointIndex = ROUTE_RULES.findIndex((r) => r.pattern === '^/api/charging-points(/|\\?|$)')
    expect(availabilityIndex).toBeLessThan(pointIndex)
    expect(Object.keys(createViteProxy())[0]).toBe(ROUTE_RULES[0].pattern)
  })

  it('reads targets from environment variables', () => {
    const proxy = createViteProxy({ RESERVATION_API_URL: 'http://reservation-stub:9999' })
    expect(proxy[ROUTE_RULES[0].pattern].target).toBe('http://reservation-stub:9999')
    expect(proxy['^/api/stations(/|\\?|$)'].target).toBe('http://localhost:8081')
  })
})
