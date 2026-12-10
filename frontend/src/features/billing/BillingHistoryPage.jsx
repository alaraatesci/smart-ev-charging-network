import { Link } from 'react-router'
import { useApiData } from '../../shared/api/useApiData.js'
import { EmptyState, ErrorMessage, Loading } from '../../shared/components/StatusMessage.jsx'
import { formatDateTime, formatEnergy, formatMoney, formatPrice } from '../../shared/format.js'
import { billingApi } from './billingApi.js'

export default function BillingHistoryPage() {
  const { data: bills, loading, error, reload } = useApiData((signal) => billingApi.listBills(signal), 'bills')

  return (
    <div className="page">
      <div className="page-header">
        <h1>Billing history</h1>
        <button type="button" className="button-secondary" onClick={reload} disabled={loading}>
          {loading ? 'Refreshing...' : 'Refresh'}
        </button>
      </div>
      <p className="hint">Invoices are created automatically shortly after a charging session is completed.
        Payment is simulated.</p>
      <ErrorMessage error={error} onRetry={reload} />
      {loading && !bills && <Loading text="Loading invoices..." />}
      {bills && bills.length === 0 && <EmptyState>You have no invoices yet.</EmptyState>}
      {bills && bills.length > 0 && (
        <div className="table-wrapper">
          <table>
            <thead>
              <tr>
                <th>Invoice</th>
                <th>Charging session</th>
                <th>Session completed</th>
                <th className="number">Energy</th>
                <th className="number">Price</th>
                <th className="number">Amount</th>
                <th>Payment</th>
              </tr>
            </thead>
            <tbody>
              {bills.map((bill) => (
                <tr key={bill.id}>
                  <td>#{bill.id}</td>
                  <td><Link to={`/charging/sessions/${bill.sessionId}`}>#{bill.sessionId}</Link></td>
                  <td>{formatDateTime(bill.sessionCompletedAt)}</td>
                  <td className="number">{formatEnergy(bill.energyKwh)}</td>
                  <td className="number">{formatPrice(bill.pricePerKwh, bill.currency)}</td>
                  <td className="number amount">{formatMoney(bill.amount, bill.currency)}</td>
                  <td><span className="badge badge-paid">{bill.paymentStatus}</span></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  )
}
