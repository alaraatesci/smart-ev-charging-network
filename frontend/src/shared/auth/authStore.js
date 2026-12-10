// Single token store for the whole app (originally Student 3's integration point).
// Student 2's login writes the session here; every API client reads the token from here.

const TOKEN_KEY = 'ev.accessToken'
const USER_KEY = 'ev.user'
const listeners = new Set()
let sessionExpired = false
let cachedUserRaw = null
let cachedUser = null

function notify() {
  listeners.forEach((listener) => listener())
}

export function getAccessToken() {
  return sessionStorage.getItem(TOKEN_KEY)
}

/** Stored user info ({ id, email }) from the login response. Stable reference for useSyncExternalStore. */
export function getUser() {
  const raw = sessionStorage.getItem(USER_KEY)
  if (raw !== cachedUserRaw) {
    cachedUserRaw = raw
    try {
      cachedUser = raw ? JSON.parse(raw) : null
    } catch {
      cachedUser = null
    }
  }
  return cachedUser
}

export function setAccessToken(token) {
  sessionStorage.setItem(TOKEN_KEY, token)
  sessionExpired = false
  notify()
}

/** Called after a successful login (Student 2's Reservation Service issues the token). */
export function setSession({ token, user = null }) {
  sessionStorage.setItem(TOKEN_KEY, token)
  if (user) sessionStorage.setItem(USER_KEY, JSON.stringify(user))
  else sessionStorage.removeItem(USER_KEY)
  sessionExpired = false
  notify()
}

export function signOut() {
  sessionStorage.removeItem(TOKEN_KEY)
  sessionStorage.removeItem(USER_KEY)
  sessionExpired = false
  notify()
}

/** Called by the HTTP clients when an API answers 401: the token is missing, invalid or expired. */
export function markSessionExpired() {
  const hadToken = Boolean(getAccessToken())
  sessionStorage.removeItem(TOKEN_KEY)
  sessionStorage.removeItem(USER_KEY)
  sessionExpired = hadToken
  notify()
}

export function isSessionExpired() {
  return sessionExpired
}

export function subscribe(listener) {
  listeners.add(listener)
  return () => listeners.delete(listener)
}

/** Reads "sub" (the user ID) for display only. The services verify the signature; the browser never trusts it. */
export function displayUserId(token) {
  if (!token) return null
  try {
    const payload = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')
    return JSON.parse(atob(payload)).sub ?? null
  } catch {
    return null
  }
}
