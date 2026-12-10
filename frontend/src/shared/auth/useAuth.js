import { useSyncExternalStore } from 'react'
import { displayUserId, getAccessToken, getUser, isSessionExpired, subscribe } from './authStore.js'

export function useAuth() {
  const token = useSyncExternalStore(subscribe, getAccessToken)
  const user = useSyncExternalStore(subscribe, getUser)
  const expired = useSyncExternalStore(subscribe, isSessionExpired)
  return {
    token,
    user,
    userId: displayUserId(token),
    isAuthenticated: Boolean(token),
    sessionExpired: expired,
  }
}
