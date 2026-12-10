import { useCallback, useEffect, useState } from 'react'
import { isAbortError } from '../../shared/api/httpClient.js'
import { billingApi } from './billingApi.js'

export const POLL_INTERVAL_MS = 2000
export const MAX_POLL_ATTEMPTS = 10

/**
 * Bounded polling for the invoice of a completed session: at most MAX_POLL_ATTEMPTS requests,
 * POLL_INTERVAL_MS apart. Timers and requests are cleaned up when the component unmounts.
 *
 * status: 'pending' (preparing) | 'ready' | 'timeout' (stopped polling, manual refresh possible) | 'error'
 */
export function useInvoicePolling(sessionId) {
  const [round, setRound] = useState(0)
  const pollKey = `${sessionId}#${round}`
  // Results are tagged with the poll key; a new key reads as 'pending' without a synchronous setState.
  const [state, setState] = useState({ key: null, status: 'pending', bill: null, error: null })

  useEffect(() => {
    const controller = new AbortController()
    let timer = null
    let attempts = 0

    async function poll() {
      attempts += 1
      try {
        const bill = await billingApi.findBillForSession(sessionId, controller.signal)
        if (bill) {
          setState({ key: pollKey, status: 'ready', bill, error: null })
        } else if (attempts >= MAX_POLL_ATTEMPTS) {
          setState({ key: pollKey, status: 'timeout', bill: null, error: null })
        } else {
          timer = setTimeout(poll, POLL_INTERVAL_MS)
        }
      } catch (error) {
        if (!isAbortError(error)) {
          setState({ key: pollKey, status: 'error', bill: null, error })
        }
      }
    }

    poll()
    return () => {
      controller.abort()
      clearTimeout(timer)
    }
  }, [sessionId, pollKey])

  const refresh = useCallback(() => setRound((value) => value + 1), [])
  const current = state.key === pollKey ? state : { status: 'pending', bill: null, error: null }
  return { status: current.status, bill: current.bill, error: current.error, refresh }
}
