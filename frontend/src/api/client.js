import { getAccessToken } from '../shared/auth/authStore.js'

/**
 * Shared API client for all teams. Every backend call goes through relative `/api/...` URLs so that the
 * Vite dev proxy (local) or nginx (Docker Compose) decides which service receives it.
 *
 * Errors are thrown as ApiError. RFC 9457 `application/problem+json` bodies are parsed into `detail`.
 */

const DEFAULT_TIMEOUT_MS = 10_000

let authTokenProvider = getAccessToken

/** Overrides where the bearer token comes from (tests). Defaults to the shared auth store. */
export function setAuthTokenProvider(provider) {
  authTokenProvider = typeof provider === 'function' ? provider : getAccessToken
}

export class ApiError extends Error {
  constructor({ status, title, detail, problem = null, cause }) {
    super(detail || title || `Request failed with status ${status}`, { cause })
    this.name = 'ApiError'
    this.status = status
    this.title = title
    this.detail = detail
    this.problem = problem
  }

  get isNetworkError() {
    return this.status === 0
  }
}

export function buildUrl(path, params = {}) {
  const query = new URLSearchParams()
  for (const [key, value] of Object.entries(params)) {
    if (value !== undefined && value !== null && String(value).trim() !== '') {
      query.set(key, String(value).trim())
    }
  }
  const qs = query.toString()
  return qs ? `${path}?${qs}` : path
}

export async function apiGet(path, { params, signal, timeoutMs = DEFAULT_TIMEOUT_MS } = {}) {
  const headers = { Accept: 'application/json, application/problem+json' }
  const token = authTokenProvider()
  if (token) {
    headers.Authorization = `Bearer ${token}`
  }
  const timeoutSignal = AbortSignal.timeout(timeoutMs)
  const combinedSignal = signal ? AbortSignal.any([signal, timeoutSignal]) : timeoutSignal

  let response
  try {
    response = await fetch(buildUrl(path, params), { method: 'GET', headers, signal: combinedSignal })
  } catch (error) {
    if (signal?.aborted) {
      throw error // caller cancelled (e.g. component unmounted); let it propagate as AbortError
    }
    const timedOut = timeoutSignal.aborted
    throw new ApiError({
      status: 0,
      title: timedOut ? 'Request timed out' : 'Network error',
      detail: timedOut
        ? 'The server did not respond in time. Please try again.'
        : 'The server could not be reached. Please check that the service is running.',
      cause: error,
    })
  }

  if (!response.ok) {
    throw await toApiError(response)
  }
  if (response.status === 204) {
    return null
  }
  return response.json()
}

async function toApiError(response) {
  const contentType = response.headers.get('content-type') || ''
  let problem = null
  if (contentType.includes('json')) {
    try {
      problem = await response.json()
    } catch {
      problem = null
    }
  }
  return new ApiError({
    status: response.status,
    title: problem?.title || response.statusText || 'Request failed',
    detail: problem?.detail || defaultDetail(response.status),
    problem,
  })
}

function defaultDetail(status) {
  if (status === 401) return 'Please sign in to continue.'
  if (status === 403) return 'You do not have permission to perform this action.'
  if (status === 404) return 'The requested resource was not found.'
  if (status === 502 || status === 503 || status === 504) return 'The service is temporarily unavailable.'
  return `Request failed with status ${status}.`
}
