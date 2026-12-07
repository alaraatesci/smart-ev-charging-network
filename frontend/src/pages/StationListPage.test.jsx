import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { describe, expect, it } from 'vitest'
import App from '../App.jsx'
import { AuthProvider } from '../auth/AuthContext.jsx'
import { jsonResponse, problemResponse, requestedPaths, STATIONS, stubFetch } from '../test/fixtures.js'

const WINDOW_QS = 'start=2026-12-10T09:00:00Z&end=2026-12-10T10:00:00Z'

function renderAt(path) {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <AuthProvider>
        <App />
      </AuthProvider>
    </MemoryRouter>,
  )
}

/** Station API returns the fixtures; availability: point 1 free, 2 booked, 9 -> Reservation error. */
function stationAndReservationStub({ reservationDown = false } = {}) {
  return stubFetch((url) => {
    const match = url.pathname.match(/^\/api\/charging-points\/(\d+)\/availability$/)
    if (match) {
      const id = Number(match[1])
      if (reservationDown || id === 9) return problemResponse(503, 'Service Unavailable', 'Reservation Service is down.')
      return jsonResponse({ available: id === 1 })
    }
    if (url.pathname === '/api/stations') return jsonResponse(STATIONS)
    return problemResponse(404, 'Not Found', 'Not found')
  })
}

describe('StationListPage', () => {
  it('shows stations with address, connector, power, price and operating status', async () => {
    stationAndReservationStub()
    renderAt('/stations')

    expect(await screen.findByRole('link', { name: 'Kadikoy Moda Charging Hub' })).toBeInTheDocument()
    expect(screen.getByText('Moda Cd. No:12, Kadikoy, Istanbul')).toBeInTheDocument()
    const point2 = screen.getByTestId('point-2')
    expect(within(point2).getByText('CCS2')).toBeInTheDocument()
    expect(within(point2).getByText('120 kW')).toBeInTheDocument()
    expect(within(point2).getByText('TRY 11.90 / kWh')).toBeInTheDocument()
    expect(within(screen.getByTestId('point-3')).getByText('Out of order')).toBeInTheDocument()
    expect(screen.getByText('2 stations found')).toBeInTheDocument()
  })

  it('sends location, connector and status filters to Station Service', async () => {
    const fetchMock = stationAndReservationStub()
    const user = userEvent.setup()
    renderAt('/stations')
    await screen.findByText('2 stations found')

    await user.type(screen.getByLabelText('Location'), 'Kadikoy')
    await user.selectOptions(screen.getByLabelText('Connector'), 'CCS2')
    await user.selectOptions(screen.getByLabelText('Operating status'), 'AVAILABLE')
    await user.click(screen.getByRole('button', { name: 'Search' }))

    await waitFor(() =>
      expect(requestedPaths(fetchMock)).toContain('/api/stations?location=Kadikoy&connectorType=CCS2&status=AVAILABLE'),
    )
  })

  it('shows an empty state when no station matches', async () => {
    stubFetch(() => jsonResponse([]))
    renderAt('/stations?location=Trabzon')
    expect(await screen.findByText('No stations match your filters.')).toBeInTheDocument()
  })

  it('shows an API error with retry', async () => {
    stubFetch(() => problemResponse(400, 'Invalid request parameter', "Invalid value 'X' for parameter 'status'."))
    renderAt('/stations')
    expect(await screen.findByText('Stations could not be loaded')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Try again' })).toBeInTheDocument()
  })

  it('rejects an invalid date range without calling the Reservation API', async () => {
    const fetchMock = stationAndReservationStub()
    renderAt('/stations?start=2026-12-10T10:00:00Z&end=2026-12-10T09:00:00Z')
    expect(await screen.findByText('The start time must be before the end time.')).toBeInTheDocument()
    await screen.findByText('2 stations found')
    expect(requestedPaths(fetchMock).some((p) => p.includes('/availability'))).toBe(false)
  })

  it('shows available, booked and unknown availability separately and skips out-of-order points', async () => {
    const fetchMock = stationAndReservationStub()
    renderAt(`/stations?${WINDOW_QS}`)

    expect(await within(await screen.findByTestId('point-1')).findByText('Free in selected time')).toBeInTheDocument()
    expect(within(screen.getByTestId('point-2')).getByText('Booked in selected time')).toBeInTheDocument()
    expect(within(screen.getByTestId('point-9')).getByText('Unable to check')).toBeInTheDocument()
    expect(within(screen.getByTestId('point-3')).getByText('Not bookable (out of order)')).toBeInTheDocument()
    expect(screen.getByText(/could not be checked for 1 charging point/)).toBeInTheDocument()

    const availabilityCalls = requestedPaths(fetchMock).filter((p) => p.includes('/availability'))
    expect(availabilityCalls).toHaveLength(3)
    expect(availabilityCalls.some((p) => p.startsWith('/api/charging-points/3/'))).toBe(false)

    // Reserve: enabled for free point, disabled for booked and out-of-order points.
    expect(screen.getByRole('link', { name: 'Reserve charging point 1' })).toHaveAttribute(
      'href',
      '/reservations/new?chargingPointId=1&start=2026-12-10T09%3A00%3A00Z&end=2026-12-10T10%3A00%3A00Z',
    )
    expect(screen.getByRole('button', { name: 'Reserve charging point 2' })).toBeDisabled()
    expect(screen.getByRole('button', { name: 'Reserve charging point 3' })).toBeDisabled()
    // Unknown availability still allows the handoff; Reservation re-checks on submit.
    expect(screen.getByRole('link', { name: 'Reserve charging point 9' })).toBeInTheDocument()
  })

  it('only checks points matching the connector filter', async () => {
    const fetchMock = stationAndReservationStub()
    renderAt(`/stations?connectorType=CCS2&${WINDOW_QS}`)
    await within(await screen.findByTestId('point-2')).findByText('Booked in selected time')
    const availabilityCalls = requestedPaths(fetchMock).filter((p) => p.includes('/availability'))
    expect(availabilityCalls).toHaveLength(1)
    expect(within(screen.getByTestId('point-1')).getByText('Not checked')).toBeInTheDocument()
  })

  it('keeps stations whose availability is unknown when filtering to bookable stations', async () => {
    stationAndReservationStub({ reservationDown: true })
    renderAt(`/stations?onlyBookable=true&${WINDOW_QS}`)
    expect(await screen.findByText(/could not be checked for 3 charging points/)).toBeInTheDocument()
    expect(screen.getByText('2 stations found')).toBeInTheDocument()
  })

  it('hides stations without a free point when "only bookable" is selected', async () => {
    stubFetch((url) => {
      if (url.pathname === '/api/stations') return jsonResponse(STATIONS)
      return jsonResponse({ available: url.pathname.startsWith('/api/charging-points/9/') })
    })
    renderAt(`/stations?onlyBookable=true&${WINDOW_QS}`)
    expect(await screen.findByText('1 station found')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Besiktas Seaside Parking' })).toBeInTheDocument()
  })
})
