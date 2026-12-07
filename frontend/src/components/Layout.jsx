import { NavLink, Outlet } from 'react-router'
import { useAuth } from '../auth/AuthContext.jsx'

const NAV_ITEMS = [
  { to: '/stations', label: 'Stations' },
  { to: '/reservations', label: 'Reservations' },
  { to: '/charging', label: 'Charging' },
  { to: '/billing', label: 'Billing' },
]

export function Layout() {
  const { isAuthenticated, user, signOut } = useAuth()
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
                <NavLink to={item.to}>{item.label}</NavLink>
              </li>
            ))}
          </ul>
        </nav>
        <div className="session">
          {isAuthenticated ? (
            <>
              <span className="muted">{user?.name || user?.email || 'Signed in'}</span>
              <button type="button" className="button button--secondary" onClick={signOut}>
                Sign out
              </button>
            </>
          ) : (
            <NavLink to="/login">Sign in</NavLink>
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
