import { useCallback, useEffect, useState } from 'react'

/**
 * Loads data for a key and cancels stale requests. `key === null` means "do not load".
 * `loading` is derived (key not yet resolved), so no state is set synchronously inside the effect.
 */
export function useAsyncResource(key, load) {
  const [reloadCount, setReloadCount] = useState(0)
  const [state, setState] = useState({ resolvedKey: undefined, data: undefined, error: null })
  const fullKey = key === null ? null : `${key}#${reloadCount}`

  useEffect(() => {
    if (fullKey === null) return undefined
    const controller = new AbortController()
    load(controller.signal).then(
      (data) => setState({ resolvedKey: fullKey, data, error: null }),
      (error) => {
        if (!controller.signal.aborted) setState({ resolvedKey: fullKey, data: undefined, error })
      },
    )
    return () => controller.abort()
    // `load` is intentionally excluded: the key fully describes the request.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [fullKey])

  const reload = useCallback(() => setReloadCount((count) => count + 1), [])
  const resolved = fullKey !== null && state.resolvedKey === fullKey
  return {
    data: resolved ? state.data : undefined,
    error: resolved ? state.error : null,
    loading: fullKey !== null && !resolved,
    reload,
  }
}
