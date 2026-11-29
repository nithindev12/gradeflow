import { createContext, useContext, useEffect, useState, type ReactNode } from 'react'
import { NavLink, Outlet, useLocation } from 'react-router'
import { UserButton } from '@clerk/react'
import { useAuthBridge } from './auth'
import { useData, useServerWaking, type Loaded } from './api'
import type { Settings } from './types'
import { ErrorState, Icon, Spinner, type IconName } from './ui'

const NAV: { to: string; label: string; icon: IconName; end?: boolean }[] = [
  { to: '/', label: 'Dashboard', icon: 'dashboard', end: true },
  { to: '/students', label: 'Students', icon: 'students', end: true },
  { to: '/students/new', label: 'Add Student', icon: 'addStudent' },
  { to: '/marksheets', label: 'Marksheets', icon: 'marksheet' },
  { to: '/analytics', label: 'Analytics', icon: 'analytics' },
  { to: '/settings', label: 'Settings', icon: 'settings' },
]

// The current settings (subjects, scale, class name) are needed on most pages.
const SettingsContext = createContext<Loaded<Settings> | null>(null)

export function useSettings(): Loaded<Settings> {
  const value = useContext(SettingsContext)
  if (!value) throw new Error('useSettings must be used inside the layout')
  return value
}

export function Layout() {
  const settings = useData<Settings>('/api/settings')
  const waking = useServerWaking()
  const { mode } = useAuthBridge()
  const [menuOpen, setMenuOpen] = useState(false)
  const location = useLocation()

  useEffect(() => setMenuOpen(false), [location.pathname])

  return (
    <SettingsContext.Provider value={settings}>
      <div className={`app ${menuOpen ? 'menu-open' : ''}`}>
        <aside className="sidebar">
          <div className="brand">
            <div className="brand-mark"><Icon name="cap" size={24} /></div>
            <div>
              <div className="brand-name">GradeFlow</div>
              <div className="brand-sub">Semester Grades</div>
            </div>
          </div>
          <div className="nav-heading">Menu</div>
          <nav className="nav">
            {NAV.map((item) => (
              <NavLink key={item.to} to={item.to} end={item.end}
                className={({ isActive }) => `nav-item ${isActive ? 'active' : ''}`}>
                <Icon name={item.icon} size={20} />
                <span>{item.label}</span>
              </NavLink>
            ))}
          </nav>
          <div className="sidebar-footer">
            {mode === 'clerk' ? (
              <div className="account"><UserButton showName /></div>
            ) : (
              <div className="dev-note">Local test mode: sign-in is off</div>
            )}
          </div>
        </aside>
        <div className="mobile-bar">
          <button className="icon-btn" onClick={() => setMenuOpen((v) => !v)} aria-label="Menu" aria-expanded={menuOpen}>
            <Icon name="menu" size={22} />
          </button>
          <span className="brand-name">GradeFlow</span>
          {mode === 'clerk' && <UserButton />}
        </div>
        <div className="scrim" onClick={() => setMenuOpen(false)} />
        <main className="main">
          {waking && (
            <div className="banner" role="status">
              <span className="spinner spinner-sm" aria-hidden="true" />
              The server is waking up after a quiet period. This can take up to a minute on the free plan…
            </div>
          )}
          {settings.error && !settings.data ? (
            <div className="page"><ErrorState error={settings.error} onRetry={settings.reload} /></div>
          ) : !settings.data ? (
            <div className="page"><Spinner label="Opening GradeFlow…" /></div>
          ) : (
            <Outlet />
          )}
        </main>
      </div>
    </SettingsContext.Provider>
  )
}

export function PageHeader({ title, subtitle, actions }: { title: string; subtitle: string; actions?: ReactNode }) {
  const { data } = useSettings()
  return (
    <header className="page-header">
      <div>
        <h1>{title}</h1>
        <p>{subtitle}</p>
      </div>
      <div className="page-header-side">
        {actions}
        {data && (
          <span className="chip" title={data.institutionName}>
            <Icon name="cap" size={15} />
            {data.className} · {data.academicYear}
          </span>
        )}
      </div>
    </header>
  )
}
