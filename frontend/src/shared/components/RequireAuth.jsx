import { Link, useLocation } from 'react-router'
import { useAuth } from '../auth/useAuth.js'

/** Shows the page only when a token is present; otherwise links to the login page and returns here after. */
export function RequireAuth({ children }) {
  const { isAuthenticated, sessionExpired } = useAuth()
  const location = useLocation()
  if (isAuthenticated) return children
  const redirect = encodeURIComponent(location.pathname + location.search)
  return (
    <div className="status status-warning" role="alert">
      <span>
        {sessionExpired ? 'Your session has expired. Please sign in again.' : 'Please sign in to continue.'}
      </span>
      <Link to={`/login?redirect=${redirect}`}>Sign in</Link>
      <Link to={`/register?redirect=${redirect}`}>Create an account</Link>
    </div>
  )
}
