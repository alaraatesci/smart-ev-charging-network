import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { describe, expect, it } from 'vitest'
import App from '../App.jsx'
import { AuthProvider } from '../auth/AuthContext.jsx'
import { setSession } from '../shared/auth/authStore.js'
import { jsonResponse, problemResponse, requestedPaths, STATIONS, stubFetch } from '../test/fixtures.js'

function renderAt(path) {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <AuthProvider>
        <App />
      </AuthProvider>
    </MemoryRouter>,
  )
}

describe('StationDetailPage', () => {
  it('shows the station and all charging points including out-of-order ones', async () => {
    stubFetch((url) => (url.pathname === '/api/stations/1' ? jsonResponse(STATIONS[0]) : jsonResponse({})))
    renderAt('/stations/1')

    expect(await screen.findByRole('heading', { name: 'Kadikoy Moda Charging Hub' })).toBeInTheDocument()
    expect(screen.getByText(/40\.9876, 29\.0259/)).toBeInTheDocument()
    expect(within(screen.getByTestId('point-1')).getByText('Type 2')).toBeInTheDocument()
    expect(within(screen.getByTestId('point-3')).getByText('CHAdeMO')).toBeInTheDocument()
    expect(within(screen.getByTestId('point-3')).getByText('Out of order')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Reserve charging point 3' })).toBeDisabled()
    expect(screen.getByRole('link', { name: 'Reserve charging point 1' })).toHaveAttribute(
      'href',
      '/reservations/new?chargingPointId=1',
    )
  })

  it('shows "Station not found" for a 404', async () => {
    stubFetch(() => problemResponse(404, 'Resource not found', 'Station with id 999 was not found.'))
    renderAt('/stations/999')
    expect(await screen.findByText('Station not found.')).toBeInTheDocument()
  })

  it('rejects a non-numeric station ID without calling the API', async () => {
    const fetchMock = stubFetch(() => jsonResponse({}))
    renderAt('/stations/abc')
    expect(await screen.findByText('Invalid station ID')).toBeInTheDocument()
    expect(fetchMock).not.toHaveBeenCalled()
  })

  it('checks availability for operational points and hands off to the reservation flow', async () => {
    setSession({ token: 'header.eyJzdWIiOiI1In0.signature', user: { id: '5', email: 'driver@example.com' } })
    const fetchMock = stubFetch((url) => {
      if (url.pathname === '/api/stations/1') return jsonResponse(STATIONS[0])
      if (url.pathname === '/api/charging-points/2') return jsonResponse(STATIONS[0].chargingPoints[1])
      return jsonResponse({ available: url.pathname.startsWith('/api/charging-points/2/') })
    })
    const user = userEvent.setup()
    renderAt('/stations/1')
    await screen.findByRole('heading', { name: 'Kadikoy Moda Charging Hub' })

    await user.type(screen.getByLabelText('Start'), '2026-12-10T09:00')
    await user.type(screen.getByLabelText('End'), '2026-12-10T10:00')
    await user.click(screen.getByRole('button', { name: 'Check availability' }))

    expect(await within(screen.getByTestId('point-2')).findByText('Free in selected time')).toBeInTheDocument()
    expect(within(screen.getByTestId('point-1')).getByText('Booked in selected time')).toBeInTheDocument()
    expect(requestedPaths(fetchMock).filter((p) => p.includes('/availability'))).toEqual([
      '/api/charging-points/1/availability?start=2026-12-10T09%3A00%3A00Z&end=2026-12-10T10%3A00%3A00Z',
      '/api/charging-points/2/availability?start=2026-12-10T09%3A00%3A00Z&end=2026-12-10T10%3A00%3A00Z',
    ])

    await user.click(screen.getByRole('link', { name: 'Reserve charging point 2' }))
    expect(await screen.findByRole('heading', { name: 'New reservation' })).toBeInTheDocument()
    expect(await screen.findByTestId('reservation-point')).toHaveTextContent('#2')
    expect(screen.getByLabelText('Start')).toHaveValue('2026-12-10T09:00')
    expect(screen.getByLabelText('End')).toHaveValue('2026-12-10T10:00')
  })
})
