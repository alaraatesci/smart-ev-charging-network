import { useEffect, useState } from 'react'

/** Seconds since `startedAt`, updated every second while `running` is true (display only). */
export function useElapsedSeconds(startedAt, running) {
  const [now, setNow] = useState(() => Date.now())

  useEffect(() => {
    if (!running) return undefined
    const timer = setInterval(() => setNow(Date.now()), 1000)
    return () => clearInterval(timer)
  }, [running])

  if (!startedAt) return 0
  return Math.max(0, Math.floor((now - new Date(startedAt).getTime()) / 1000))
}
