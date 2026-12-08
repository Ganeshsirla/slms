import { Link, NavLink, Outlet } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext.jsx';
import Icon from './Icon.jsx';

export default function PublicLayout() {
  const { user } = useAuth();
  const home = user?.role === 'STUDENT' ? '/me' : user ? '/staff' : null;

  return (
    <div className="flex min-h-screen flex-col">
      <header className="sticky top-0 z-30 border-b border-ink-100 bg-cream/90 backdrop-blur">
        <div className="mx-auto flex h-16 w-full max-w-6xl items-center gap-4 px-4 sm:px-6">
          <Link to="/" className="flex items-center gap-3">
            <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-brand-700 font-display text-base font-bold text-white">
              S
            </span>
            <span className="font-display text-lg font-semibold text-ink-900">Smart Library</span>
          </Link>
          <nav className="ml-auto flex items-center gap-1 sm:gap-2" aria-label="Public navigation">
            <NavLink
              to="/"
              end
              className={({ isActive }) =>
                `hidden rounded-lg px-3 py-2 text-sm font-medium sm:block ${
                  isActive ? 'text-brand-700' : 'text-ink-600 hover:text-ink-900'
                }`
              }
            >
              Catalogue
            </NavLink>
            {user ? (
              <Link to={home} className="btn-primary btn-sm">
                {user.role === 'STUDENT' ? 'My dashboard' : 'Staff console'}
                <Icon name="arrow" className="h-4 w-4" />
              </Link>
            ) : (
              <>
                <Link to="/login" className="btn-ghost btn-sm">
                  Sign in
                </Link>
                <Link to="/register" className="btn-primary btn-sm">
                  Join the library
                </Link>
              </>
            )}
          </nav>
        </div>
      </header>

      <div className="flex-1">
        <Outlet />
      </div>

      <footer className="border-t border-ink-100 bg-white/60">
        <div className="mx-auto flex w-full max-w-6xl flex-col gap-2 px-4 py-8 text-sm text-ink-500 sm:flex-row sm:items-center sm:justify-between sm:px-6">
          <p>Smart Library Management System · final year project</p>
          <p className="text-xs">
            Java · Spring Boot · React · MySQL · explainable search, recommendations, risk &amp; forecasting
          </p>
        </div>
      </footer>
    </div>
  );
}
