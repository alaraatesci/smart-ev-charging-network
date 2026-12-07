import { describe, expect, it } from 'vitest'
import { ApiError, apiGet, buildUrl, setAuthTokenProvider } from './client.js'
import { jsonResponse, problemResponse, stubFetch } from '../test/fixtures.js'

describe('buildUrl', () => {
  it('drops empty parameters and encodes values', () => {
    expect(buildUrl('/api/stations', { location: ' Kadikoy ', connectorType: '', status: undefined })).toBe(
      '/api/stations?location=Kadikoy',
    )
    expect(buildUrl('/api/stations', {})).toBe('/api/stations')
  })
})

describe('apiGet', () => {
  it('parses problem+json errors into ApiError', async () => {
    stubFetch(() => problemResponse(400, 'Invalid request parameter', "Invalid value 'X' for parameter 'status'."))
    const error = await apiGet('/api/stations').catch((e) => e)
    expect(error).toBeInstanceOf(ApiError)
    expect(error.status).toBe(400)
    expect(error.message).toBe("Invalid value 'X' for parameter 'status'.")
  })

  it('reports network failures as status 0', async () => {
    stubFetch(() => {
      throw new TypeError('Failed to fetch')
    })
    const error = await apiGet('/api/stations').catch((e) => e)
    expect(error.isNetworkError).toBe(true)
    expect(error.title).toBe('Network error')
  })

  it('sends the bearer token from the auth provider', async () => {
    const fetchMock = stubFetch(() => jsonResponse([]))
    setAuthTokenProvider(() => 'test-token')
    await apiGet('/api/reservations')
    setAuthTokenProvider(null)
    expect(fetchMock.mock.calls[0][1].headers.Authorization).toBe('Bearer test-token')
  })
})
