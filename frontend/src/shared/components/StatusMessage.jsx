export function Loading({ text = 'Loading...' }) {
  return (
    <p className="status status-loading" role="status">
      <span className="spinner" aria-hidden="true" /> {text}
    </p>
  )
}

export function ErrorMessage({ error, onRetry }) {
  if (!error) return null
  return (
    <div className="status status-error" role="alert">
      <strong>{error.problem?.title || 'Something went wrong'}</strong>
      <span>{error.message}</span>
      {onRetry && (
        <button type="button" className="button-secondary" onClick={onRetry}>
          Try again
        </button>
      )}
    </div>
  )
}

export function EmptyState({ children }) {
  return <p className="status status-empty">{children}</p>
}
