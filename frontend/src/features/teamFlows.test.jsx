import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { describe, expect, it } from 'vitest'
import App from '../App.jsx'
import { getAccessToken, setSession } from '../shared/auth/authStore.js'
import { jsonResponse, problemResponse, requestedPaths, STATIONS, stubFetch } from '../test/fixtures.js'

const TOKEN = 'header.eyJzdWIiOiI1In0.signature'

function renderAt(path) {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <App />
    </MemoryRouter>,
  )
}

function signIn() {
  setSession({ token: TOKEN, user: { id: '5', email: 'driver@example.com' } })
}

function reservation(overrides) {
  return {
    id: 10, userId: '5', chargingPointId: 2, status: 'ACTIVE', pricePerKwh: 11.9, currency: 'TRY',
    startTime: '2099-01-01T09:00:00Z', endTime: '2099-01-01T10:00:00Z', ...overrides,
  }
}

describe('Reservation screens (Student 2)', () => {
  it('asks for sign-in on protected pages and keeps the target page', async () => {
    renderAt('/reservations/new?chargingPointId=2')
    expect(await screen.findByText('Please sign in to continue.')).toBeInTheDocument()
    expect(within(screen.getByRole('alert')).getByRole('link', { name: 'Sign in' })).toHaveAttribute(
      'href', '/login?redirect=%2Freservations%2Fnew%3FchargingPointId%3D2')
  })

  it('logs in through Reservation Service and returns to the redirect target', async () => {
    const fetchMock = stubFetch((url) => {
      if (url.pathname === '/api/auth/login') {
        return jsonResponse({ accessToken: TOKEN, tokenType: 'Bearer', userId: '5', email: 'driver@example.com' })
      }
      if (url.pathname === '/api/reservations/user') return jsonResponse([])
      return jsonResponse({})
    })
    const user = userEvent.setup()
    renderAt('/login?redirect=%2Freservations')

    await user.type(screen.getByLabelText('Email'), 'driver@example.com')
    await user.type(screen.getByLabelText('Password'), 'secret123')
    await user.click(screen.getByRole('button', { name: 'Sign in' }))

    expect(await screen.findByRole('heading', { name: 'My reservations' })).toBeInTheDocument()
    expect(getAccessToken()).toBe(TOKEN)
    expect(screen.getByText('driver@example.com')).toBeInTheDocument()
    const [, loginInit] = fetchMock.mock.calls[0]
    expect(loginInit.headers.Authorization).toBeUndefined()
    expect(JSON.parse(loginInit.body)).toEqual({ email: 'driver@example.com', password: 'secret123' })
  })

  it('shows login errors without signing in', async () => {
    stubFetch(() => problemResponse(401, 'Unauthorized', 'Invalid email or password.'))
    const user = userEvent.setup()
    renderAt('/login')
    await user.type(screen.getByLabelText('Email'), 'a@example.com')
    await user.type(screen.getByLabelText('Password'), 'wrong-pass')
    await user.click(screen.getByRole('button', { name: 'Sign in' }))
    expect(await screen.findByText('Invalid email or password.')).toBeInTheDocument()
    expect(getAccessToken()).toBeNull()
  })

  it('creates a reservation with ISO UTC times and the bearer token', async () => {
    signIn()
    const fetchMock = stubFetch((url) => {
      if (url.pathname === '/api/charging-points/2') return jsonResponse(STATIONS[0].chargingPoints[1])
      if (url.pathname === '/api/reservations') return jsonResponse(reservation({ id: 42 }))
      if (url.pathname === '/api/reservations/user') return jsonResponse([reservation({ id: 42 })])
      return jsonResponse({})
    })
    const user = userEvent.setup()
    renderAt('/reservations/new?chargingPointId=2&start=2099-01-01T09:00:00Z&end=2099-01-01T10:00:00Z')

    expect(await screen.findByTestId('reservation-point')).toHaveTextContent('#2')
    await user.click(screen.getByRole('button', { name: 'Confirm reservation' }))

    expect(await screen.findByText(/Reservation #42 created/)).toBeInTheDocument()
    const call = fetchMock.mock.calls.find(([input, init]) => String(input) === '/api/reservations' && init.method === 'POST')
    expect(call[1].headers.Authorization).toBe(`Bearer ${TOKEN}`)
    expect(JSON.parse(call[1].body)).toEqual({
      chargingPointId: 2, startTime: '2099-01-01T09:00:00Z', endTime: '2099-01-01T10:00:00Z',
    })
  })

  it('shows the 409 conflict message from Reservation Service', async () => {
    signIn()
    stubFetch((url) => {
      if (url.pathname === '/api/charging-points/2') return jsonResponse(STATIONS[0].chargingPoints[1])
      return problemResponse(409, 'Conflict', 'Charging point is already reserved for this time.')
    })
    const user = userEvent.setup()
    renderAt('/reservations/new?chargingPointId=2&start=2099-01-01T09:00:00Z&end=2099-01-01T10:00:00Z')
    await user.click(await screen.findByRole('button', { name: 'Confirm reservation' }))
    expect(await screen.findByText('Charging point is already reserved for this time.')).toBeInTheDocument()
  })

  it('lists reservations, cancels one and links current ones to charging', async () => {
    signIn()
    const now = Date.now()
    const current = reservation({
      id: 11, startTime: new Date(now - 60_000).toISOString(), endTime: new Date(now + 3_600_000).toISOString(),
    })
    const fetchMock = stubFetch((url) => {
      if (url.pathname === '/api/reservations/user') {
        return jsonResponse([reservation({ id: 10 }), current, reservation({ id: 9, status: 'CANCELLED' })])
      }
      if (url.pathname === '/api/reservations/10/cancel') return jsonResponse(reservation({ id: 10, status: 'CANCELLED' }))
      return jsonResponse({})
    })
    const user = userEvent.setup()
    renderAt('/reservations')

    const row11 = await screen.findByTestId('reservation-11')
    expect(within(row11).getByRole('link', { name: 'Start charging' })).toHaveAttribute('href', '/charging?reservationId=11')
    expect(within(screen.getByTestId('reservation-10')).getByText('Charging opens at the start time')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Cancel reservation 10' }))
    expect(await within(await screen.findByTestId('reservation-10')).findByText('CANCELLED')).toBeInTheDocument()
    expect(requestedPaths(fetchMock)).toContain('/api/reservations/10/cancel')
    expect(fetchMock.mock.calls.find(([input]) => String(input) === '/api/reservations/10/cancel')[1].method).toBe('PUT')
  })

  it('signs out when a protected API answers 401', async () => {
    signIn()
    stubFetch(() => problemResponse(401, 'Unauthorized', 'Token expired.'))
    renderAt('/reservations')
    expect(await screen.findByText('Your session has expired. Please sign in again.')).toBeInTheDocument()
    expect(getAccessToken()).toBeNull()
  })
})

describe('Charging and billing screens (Student 3)', () => {
  it('starts charging for a reservation, stops it and shows the invoice', async () => {
    signIn()
    const active = { id: 7, reservationId: 11, chargingPointId: 2, status: 'ACTIVE', startedAt: new Date().toISOString(), pricePerKwh: 11.9, currency: 'TRY' }
    const completed = { ...active, status: 'COMPLETED', endedAt: new Date().toISOString(), durationSeconds: 75, energyKwh: 2.5 }
    const fetchMock = stubFetch((url) => {
      if (url.pathname === '/api/charging/sessions') return jsonResponse(active, 201)
      if (url.pathname === '/api/charging/sessions/7') return jsonResponse(active)
      if (url.pathname === '/api/charging/sessions/7/stop') return jsonResponse(completed)
      if (url.pathname === '/api/billing/bills') {
        return jsonResponse([{ id: 3, sessionId: 7, amount: 29.75, currency: 'TRY', paymentStatus: 'SIMULATED_PAID', createdAt: new Date().toISOString() }])
      }
      return jsonResponse({})
    })
    const user = userEvent.setup()
    renderAt('/charging?reservationId=11')

    expect(screen.getByLabelText('Reservation ID')).toHaveValue(11)
    await user.click(screen.getByRole('button', { name: 'Start charging' }))
    await user.click(await screen.findByRole('button', { name: 'Stop charging' }))

    expect(await screen.findByText('2.500 kWh')).toBeInTheDocument()
    expect(await screen.findByText('SIMULATED_PAID')).toBeInTheDocument()
    expect(requestedPaths(fetchMock)).toContain('/api/billing/bills?sessionId=7')
    const start = fetchMock.mock.calls.find(([input]) => String(input) === '/api/charging/sessions')
    expect(JSON.parse(start[1].body)).toEqual({ reservationId: 11 })
    expect(start[1].headers.Authorization).toBe(`Bearer ${TOKEN}`)
  })

  it('shows the billing history', async () => {
    signIn()
    stubFetch(() => jsonResponse([
      { id: 3, sessionId: 7, sessionCompletedAt: '2026-12-10T10:00:00Z', energyKwh: 2.5, pricePerKwh: 11.9, amount: 29.75, currency: 'TRY', paymentStatus: 'SIMULATED_PAID' },
    ]))
    renderAt('/billing/history')
    expect(await screen.findByText('#3')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: '#7' })).toHaveAttribute('href', '/charging/sessions/7')
  })
})
