import { useEffect, useState } from 'react';
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext.jsx';
import { notificationsApi } from '../api/index.js';
import Icon from './Icon.jsx';
import { Badge } from './ui.jsx';
import { titleCase } from '../utils/format.js';

const studentNav = [
  { to: '/me', label: 'Dashboard', icon: 'home', end: true },
  { to: '/me/loans', label: 'My loans', icon: 'loans' },
  { to: '/me/reservations', label: 'Reservations', icon: 'reservation' },
  { to: '/me/fines', label: 'Fines', icon: 'money' },
  { to: '/me/recommendations', label: 'For you', icon: 'sparkle' },
  { to: '/notifications', label: 'Notifications', icon: 'bell' },
  { to: '/', label: 'Browse catalogue', icon: 'search' },
];

const staffNav = [
  { to: '/staff', label: 'Dashboard', icon: 'chart', end: true },
  { to: '/staff/circulation', label: 'Circulation', icon: 'scan' },
  { to: '/staff/books', label: 'Catalogue', icon: 'book' },
  { to: '/staff/members', label: 'Members', icon: 'users' },
  { to: '/staff/fines', label: 'Fines', icon: 'money' },
  { to: '/staff/reports', label: 'Reports', icon: 'chart' },
  { to: '/notifications', label: 'Notifications', icon: 'bell' },
  { to: '/', label: 'Public catalogue', icon: 'search' },
];

export default function Layout() {
  const { user, logout, isStaff, isAdmin } = useAuth();
  const [open, setOpen] = useState(false);
  const [unread, setUnread] = useState(0);
  const location = useLocation();
  const navigate = useNavigate();

  useEffect(() => {
    setOpen(false);
  }, [location.pathname]);

  useEffect(() => {
    if (!user) return undefined;
    let active = true;
    const load = () =>
      notificationsApi
        .unread()
        .then(({ data }) => active && setUnread(data.unread))
        .catch(() => {});
    load();
    const timer = window.setInterval(load, 60000);
    return () => {
      active = false;
      window.clearInterval(timer);
    };
  }, [user, location.pathname]);

  const nav = isStaff ? staffNav : studentNav;
  const items = isAdmin
    ? [...nav.slice(0, -2), { to: '/staff/admin', label: 'Administration', icon: 'settings' }, ...nav.slice(-2)]
    : nav;

  const handleLogout = () => {
    logout();
    navigate('/');
  };

  const navLink = (item) => (
    <NavLink
      key={item.to}
      to={item.to}
      end={item.end}
      className={({ isActive }) =>
        `flex items-center gap-3 rounded-xl px-3 py-2.5 text-sm font-medium transition ${
          isActive ? 'bg-brand-50 text-brand-800' : 'text-ink-600 hover:bg-ink-50 hover:text-ink-900'
        }`
      }
    >
      <Icon name={item.icon} className="h-[18px] w-[18px]" />
      <span className="flex-1">{item.label}</span>
      {item.icon === 'bell' && unread > 0 && (
        <span className="rounded-full bg-rose-600 px-1.5 py-0.5 text-[10px] font-bold text-white">{unread}</span>
      )}
    </NavLink>
  );

  return (
    <div className="min-h-screen lg:grid lg:grid-cols-[264px_1fr]">
      <aside className="hidden border-r border-ink-100 bg-white/70 lg:flex lg:flex-col">
        <Link to={isStaff ? '/staff' : '/me'} className="flex items-center gap-3 px-6 py-6">
          <span className="flex h-10 w-10 items-center justify-center rounded-xl bg-brand-700 font-display text-lg font-bold text-white">
            S
          </span>
          <span>
            <span className="block font-display text-lg font-semibold leading-tight text-ink-900">
              Smart Library
            </span>
            <span className="block text-[11px] uppercase tracking-[0.16em] text-ink-400">
              {isStaff ? 'Staff console' : 'Student portal'}
            </span>
          </span>
        </Link>
        <nav className="flex-1 space-y-1 px-3" aria-label="Main navigation">
          {items.map(navLink)}
        </nav>
        <div className="border-t border-ink-100 p-4">
          <div className="mb-3 rounded-xl bg-ink-50 p-3">
            <p className="truncate text-sm font-semibold text-ink-800">{user.name}</p>
            <p className="truncate text-xs text-ink-500">{user.email}</p>
            <div className="mt-2 flex items-center gap-1.5">
              <Badge tone={isStaff ? 'info' : 'neutral'}>{titleCase(user.role)}</Badge>
              {user.member?.blocked && <Badge tone="danger">Blocked</Badge>}
            </div>
          </div>
          <button type="button" onClick={handleLogout} className="btn-ghost w-full justify-start">
            <Icon name="logout" className="h-[18px] w-[18px]" />
            Sign out
          </button>
        </div>
      </aside>

      <div className="flex min-h-screen flex-col">
        <header className="sticky top-0 z-30 border-b border-ink-100 bg-cream/90 backdrop-blur">
          <div className="flex h-16 items-center gap-3 px-4 sm:px-6 lg:px-10">
            <button
              type="button"
              className="btn-ghost btn-sm lg:hidden"
              onClick={() => setOpen((value) => !value)}
              aria-expanded={open}
              aria-label="Toggle navigation"
            >
              <Icon name={open ? 'close' : 'menu'} />
            </button>
            <div className="flex-1">
              <p className="text-sm font-semibold text-ink-800">
                {isStaff ? 'Library operations' : 'Your library'}
              </p>
              <p className="hidden text-xs text-ink-400 sm:block">
                {isStaff ? 'Issue, return, reserve and analyse' : 'Borrow, reserve and discover'}
              </p>
            </div>
            <Link
              to="/notifications"
              className="relative rounded-xl p-2 text-ink-500 hover:bg-white hover:text-ink-900"
              aria-label={`Notifications${unread ? `, ${unread} unread` : ''}`}
            >
              <Icon name="bell" />
              {unread > 0 && (
                <span className="absolute -right-0.5 -top-0.5 flex h-4 min-w-4 items-center justify-center rounded-full bg-rose-600 px-1 text-[10px] font-bold text-white">
                  {unread > 9 ? '9+' : unread}
                </span>
              )}
            </Link>
            <Link to={isStaff ? '/staff' : '/me'} className="hidden items-center gap-2 sm:flex">
              <span className="flex h-9 w-9 items-center justify-center rounded-full bg-brand-100 text-xs font-bold text-brand-800">
                {user.name?.slice(0, 2).toUpperCase()}
              </span>
            </Link>
          </div>

          {open && (
            <nav className="space-y-1 border-t border-ink-100 bg-white px-3 py-3 lg:hidden" aria-label="Mobile navigation">
              {items.map(navLink)}
              <button type="button" onClick={handleLogout} className="btn-ghost w-full justify-start">
                <Icon name="logout" className="h-[18px] w-[18px]" />
                Sign out
              </button>
            </nav>
          )}
        </header>

        <main className="mx-auto w-full max-w-7xl flex-1 px-4 py-8 sm:px-6 lg:px-10">
          <Outlet />
        </main>
        <footer className="border-t border-ink-100 py-5 text-center text-xs text-ink-400">
          Smart Library Management System · final year project · built with Spring Boot &amp; React
        </footer>
      </div>
    </div>
  );
}
