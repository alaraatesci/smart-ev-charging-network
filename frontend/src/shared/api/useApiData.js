import { useCallback, useEffect, useRef, useState } from 'react'
import { isAbortError } from './httpClient.js'

/**
 * Loads data when the component mounts or `key` changes. The request is aborted when the component
 * unmounts (the user leaves the page) or before a newer request starts. The previous data stays visible
 * while a reload is running. `loading` is derived from the request key, so the effect never sets state
 * synchronously (react-hooks/set-state-in-effect).
 */
export function useApiData(load, key) {
  const loadRef = useRef(load)
  useEffect(() => {
    loadRef.current = load
  })

  const [reloadCount, setReloadCount] = useState(0)
  const requestKey = `${key}#${reloadCount}`
  const [state, setState] = useState({ resolvedKey: null, data: null, error: null })

  useEffect(() => {
    const controller = new AbortController()
    loadRef.current(controller.signal)
      .then((data) => setState({ resolvedKey: requestKey, data, error: null }))
      .catch((error) => {
        if (!isAbortError(error)) {
          setState((previous) => ({ resolvedKey: requestKey, data: previous.data, error }))
        }
      })
    return () => controller.abort()
  }, [requestKey])

  const reload = useCallback(() => setReloadCount((count) => count + 1), [])
  const resolved = state.resolvedKey === requestKey
  return { data: state.data, loading: !resolved, error: resolved ? state.error : null, reload }
}
