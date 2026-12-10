import { setSession, signOut } from '../shared/auth/authStore.js'
import { useAuth as useAuthState } from '../shared/auth/useAuth.js'

/**
 * Shared authentication API for all screens. The state lives in shared/auth/authStore.js (sessionStorage);
 * Student 2's login page calls signIn({ token, user }). Station pages are public and never require a token.
 */
export function AuthProvider({ children }) {
  return children
}

// eslint-disable-next-line react-refresh/only-export-components
export function useAuth() {
  const state = useAuthState()
  return { ...state, signIn: setSession, signOut }
}
