import { NavLink, Outlet } from 'react-router'
import { useAuth } from '../auth/AuthContext.jsx'

const NAV_ITEMS = [
  { to: '/stations', label: 'Stations' },
  { to: '/reservations', label: 'My reservations', end: true },
  { to: '/charging', label: 'Charging', end: true },
  { to: '/charging/history', label: 'Charging history' },
  { to: '/billing/history', label: 'Billing' },
]

export function Layout() {
  const { isAuthenticated, user, userId, signOut } = useAuth()
  return (
    <div className="app">
      <header className="app-header">
        <NavLink to="/stations" className="brand">
          ⚡ Smart EV Charging
        </NavLink>
        <nav aria-label="Main">
          <ul>
            {NAV_ITEMS.map((item) => (
              <li key={item.to}>
                <NavLink to={item.to} end={item.end}>{item.label}</NavLink>
              </li>
            ))}
          </ul>
        </nav>
        <div className="session">
          {isAuthenticated ? (
            <>
              <span className="muted">{user?.email || (userId ? `User #${userId}` : 'Signed in')}</span>
              <button type="button" className="button button--secondary" onClick={signOut}>
                Sign out
              </button>
            </>
          ) : (
            <>
              <NavLink to="/login">Sign in</NavLink>
              <NavLink to="/register">Create account</NavLink>
            </>
          )}
        </div>
      </header>
      <main className="app-main">
        <Outlet />
      </main>
      <footer className="app-footer muted">COMP301 Smart EV Charging Network · simulated data, no real payments</footer>
    </div>
  )
}
