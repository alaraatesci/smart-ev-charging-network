import { useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router'
import { ErrorMessage } from '../../shared/components/StatusMessage.jsx'
import { safeRedirect } from './LoginPage.jsx'
import { reservationApi } from './reservationApi.js'

export default function RegisterPage() {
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
      await reservationApi.register(email, password)
      navigate(`/login?registered=1&redirect=${encodeURIComponent(redirect)}`, { replace: true })
    } catch (registerError) {
      setError(registerError)
      setPending(false)
    }
  }

  return (
    <div className="page">
      <h1>Create account</h1>
      <form className="card auth-card" onSubmit={submit} aria-label="Create account">
        <ErrorMessage error={error} />
        <label htmlFor="register-email">Email</label>
        <input id="register-email" type="email" autoComplete="username" value={email}
          onChange={(event) => setEmail(event.target.value)} required />
        <label htmlFor="register-password">Password (at least 6 characters)</label>
        <input id="register-password" type="password" autoComplete="new-password" minLength={6} value={password}
          onChange={(event) => setPassword(event.target.value)} required />
        <div className="row">
          <button type="submit" disabled={pending}>{pending ? 'Creating...' : 'Create account'}</button>
        </div>
        <p className="hint">
          Already registered? <Link to={`/login?redirect=${encodeURIComponent(redirect)}`}>Sign in</Link>.
        </p>
      </form>
    </div>
  )
}
