import { getAccessToken, markSessionExpired } from '../auth/authStore.js'

/** Error raised for non-2xx responses. `problem` is the RFC 9457 Problem Details body when available. */
export class ApiError extends Error {
  constructor(status, problem) {
    super(problem?.detail || problem?.title || defaultMessage(status))
    this.name = 'ApiError'
    this.status = status
    this.problem = problem
    this.errorCode = problem?.errorCode
  }
}

function defaultMessage(status) {
  if (status === 0) return 'The server could not be reached. Check that the services are running.'
  if (status === 401) return 'Your session has expired. Please sign in again.'
  if (status >= 500) return `The service is temporarily unavailable (HTTP ${status}). Please try again.`
  return `The request failed (HTTP ${status}).`
}

function parseJson(text) {
  try {
    return JSON.parse(text)
  } catch {
    return null
  }
}

/**
 * Calls a backend API through the shared proxy (Vite in development, nginx in Docker) with the bearer token.
 * Pass an AbortSignal so requests are cancelled when the user leaves the page.
 */
export async function apiRequest(path, { method = 'GET', body, signal, auth = true } = {}) {
  const headers = { Accept: 'application/json, application/problem+json' }
  // auth: false for login/registration: no token is sent and a 401 does not end the session.
  const token = auth ? getAccessToken() : null
  if (token) headers.Authorization = `Bearer ${token}`
  if (body !== undefined) headers['Content-Type'] = 'application/json'

  let response
  try {
    response = await fetch(path, {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
      signal,
    })
  } catch (error) {
    if (error.name === 'AbortError') throw error
    throw new ApiError(0, null)
  }

  const text = await response.text()
  const data = text ? parseJson(text) : null
  if (response.status === 401 && auth) {
    markSessionExpired()
  }
  if (!response.ok) {
    throw new ApiError(response.status, data)
  }
  return data
}

export function isAbortError(error) {
  return error?.name === 'AbortError'
}
