import { apiRequest } from '../../shared/api/httpClient.js'

// Billing Service, reached through the /api/billing proxy route.
export const billingApi = {
  listBills: (signal) => apiRequest('/api/billing/bills', { signal }),
  /** Resolves to the bill of the session, or null while the invoice is still being prepared. */
  findBillForSession: async (sessionId, signal) => {
    const bills = await apiRequest(`/api/billing/bills?sessionId=${encodeURIComponent(sessionId)}`, { signal })
    return bills?.[0] ?? null
  },
}
