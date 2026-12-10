import { useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router'
import { setSession } from '../../shared/auth/authStore.js'
import { ErrorMessage } from '../../shared/components/StatusMessage.jsx'
import { reservationApi } from './reservationApi.js'

/** Sign-in (Student 2's flow, moved into the shared app). Returns to ?redirect= after login. */
export default function LoginPage() {
  const [params] = useSearchParams()
  const navigate = useNavigate()
  const redirect = safeRedirect(params.get('redirect'))
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [pending, setPending] = useState(false)
  const [error, setError] = useState(null)

  async function submit(event) {
    event.preventDefault()
    setPending(true)
    setError(null)
    try {
      const result = await reservationApi.login(email, password)
      setSession({ token: result.accessToken, user: { id: result.userId, email: result.email } })
      navigate(redirect, { replace: true })
    } catch (loginError) {
      setError(loginError)
      setPending(false)
    }
  }

  return (
    <div className="page">
      <h1>Sign in</h1>
      {params.get('registered') && (
        <p className="status status-success" role="status">Account created. You can now sign in.</p>
      )}
      <form className="card auth-card" onSubmit={submit} aria-label="Sign in">
        <ErrorMessage error={error} />
        <label htmlFor="login-email">Email</label>
        <input id="login-email" type="email" autoComplete="username" value={email}
          onChange={(event) => setEmail(event.target.value)} required />
        <label htmlFor="login-password">Password</label>
        <input id="login-password" type="password" autoComplete="current-password" value={password}
          onChange={(event) => setPassword(event.target.value)} required />
        <div className="row">
          <button type="submit" disabled={pending}>{pending ? 'Signing in...' : 'Sign in'}</button>
        </div>
        <p className="hint">
          No account yet? <Link to={`/register?redirect=${encodeURIComponent(redirect)}`}>Create one</Link>.
        </p>
      </form>
    </div>
  )
}

/** Only allow in-app paths, never another origin. */
// eslint-disable-next-line react-refresh/only-export-components
export function safeRedirect(value) {
  return value && value.startsWith('/') && !value.startsWith('//') ? value : '/reservations'
}
