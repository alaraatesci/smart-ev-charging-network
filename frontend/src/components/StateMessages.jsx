export function LoadingState({ message = 'Loading…' }) {
  return (
    <p className="state state--loading" role="status" aria-live="polite">
      {message}
    </p>
  )
}

export function EmptyState({ title, children }) {
  return (
    <div className="state state--empty" role="status">
      <strong>{title}</strong>
      {children && <p>{children}</p>}
    </div>
  )
}

export function ErrorState({ title = 'Something went wrong', error, onRetry }) {
  return (
    <div className="state state--error" role="alert">
      <strong>{title}</strong>
      {error && <p>{error.detail || error.message}</p>}
      {onRetry && (
        <button type="button" className="button button--secondary" onClick={onRetry}>
          Try again
        </button>
      )}
    </div>
  )
}
