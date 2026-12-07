// Deterministic time zone for datetime-local <-> ISO conversions in tests.
process.env.TZ = 'UTC'

import '@testing-library/jest-dom/vitest'
import { cleanup } from '@testing-library/react'
import { afterEach } from 'vitest'

afterEach(() => {
  cleanup()
  sessionStorage.clear()
})
