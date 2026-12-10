import { Link } from 'react-router'
import { ErrorMessage } from '../../shared/components/StatusMessage.jsx'
import { formatDateTime, formatMoney } from '../../shared/format.js'
import { useInvoicePolling } from './useInvoicePolling.js'

/** Rendered only for a COMPLETED session: shows the invoice or "Preparing your invoice…". */
export function InvoiceStatus({ sessionId }) {
  const { status, bill, error, refresh } = useInvoicePolling(sessionId)

  return (
    <section className="card" aria-live="polite">
      <h2>Invoice</h2>
      {status === 'pending' && (
        <p className="status status-loading" role="status">
          <span className="spinner" aria-hidden="true" /> Preparing your invoice…
        </p>
      )}
      {status === 'timeout' && (
        <div className="status status-warning">
          <span>Your invoice is taking longer than expected. It will appear as soon as Billing processes the
            charging event.</span>
          <button type="button" className="button-secondary" onClick={refresh}>Refresh</button>
        </div>
      )}
      {status === 'error' && <ErrorMessage error={error} onRetry={refresh} />}
      {status === 'ready' && (
        <>
          <dl className="details">
            <dt>Invoice</dt>
            <dd>#{bill.id}</dd>
            <dt>Amount</dt>
            <dd className="amount">{formatMoney(bill.amount, bill.currency)}</dd>
            <dt>Payment status</dt>
            <dd><span className="badge badge-paid">{bill.paymentStatus}</span></dd>
            <dt>Created</dt>
            <dd>{formatDateTime(bill.createdAt)}</dd>
          </dl>
          <Link to="/billing/history">View billing history</Link>
        </>
      )}
    </section>
  )
}
