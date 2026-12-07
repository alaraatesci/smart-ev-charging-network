import { describe, expect, it } from 'vitest'
import { mapWithConcurrency } from './mapWithConcurrency.js'

describe('mapWithConcurrency', () => {
  it('never exceeds the limit and preserves order', async () => {
    let inFlight = 0
    let maxInFlight = 0
    const result = await mapWithConcurrency([1, 2, 3, 4, 5, 6, 7, 8, 9, 10], 3, async (n) => {
      inFlight++
      maxInFlight = Math.max(maxInFlight, inFlight)
      await new Promise((resolve) => setTimeout(resolve, 5 + (n % 3)))
      inFlight--
      return n * 10
    })
    expect(maxInFlight).toBe(3)
    expect(result).toEqual([10, 20, 30, 40, 50, 60, 70, 80, 90, 100])
  })

  it('handles an empty list', async () => {
    expect(await mapWithConcurrency([], 4, async () => 1)).toEqual([])
  })
})
