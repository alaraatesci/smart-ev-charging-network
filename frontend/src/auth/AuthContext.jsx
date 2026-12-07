import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react'
import { setAuthTokenProvider } from '../api/client.js'

/**
 * Shared authentication state. Student 2 owns login and JWT issuance: their login page calls
 * `signIn({ token, user })` after POST /api/auth/login. Station pages are public and never require a token.
 */
const AuthContext = createContext(null)
const STORAGE_KEY = 'ev.auth'

function readStoredSession() {
  try {
    return JSON.parse(sessionStorage.getItem(STORAGE_KEY)) || null
  } catch {
    return null
  }
}

export function AuthProvider({ children }) {
  const [session, setSession] = useState(readStoredSession)

  useEffect(() => {
    setAuthTokenProvider(() => session?.token ?? null)
  }, [session])

  const signIn = useCallback(({ token, user = null }) => {
    const next = { token, user }
    sessionStorage.setItem(STORAGE_KEY, JSON.stringify(next))
    setSession(next)
  }, [])

  const signOut = useCallback(() => {
    sessionStorage.removeItem(STORAGE_KEY)
    setSession(null)
  }, [])

  const value = useMemo(
    () => ({ token: session?.token ?? null, user: session?.user ?? null, isAuthenticated: Boolean(session?.token), signIn, signOut }),
    [session, signIn, signOut],
  )
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

// eslint-disable-next-line react-refresh/only-export-components
export function useAuth() {
  const context = useContext(AuthContext)
  if (!context) {
    throw new Error('useAuth must be used inside <AuthProvider>.')
  }
  return context
}
