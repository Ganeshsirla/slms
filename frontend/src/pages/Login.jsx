import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext.jsx';
import { errorMessage } from '../api/client.js';
import Icon from '../components/Icon.jsx';

const DEMO_ACCOUNTS = [
  { role: 'Student', email: 'aarav.mehta@student.slms.local' },
  { role: 'Librarian', email: 'librarian@slms.local' },
  { role: 'Admin', email: 'admin@slms.local' },
];

export default function Login() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [form, setForm] = useState({ email: '', password: '' });
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  const submit = async (event) => {
    event.preventDefault();
    setError('');
    setBusy(true);
    try {
      const user = await login(form.email.trim(), form.password);
      const fallback = user.role === 'STUDENT' ? '/me' : '/staff';
      navigate(location.state?.from || fallback, { replace: true });
    } catch (err) {
      setError(errorMessage(err, 'Could not sign in.'));
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="grid min-h-screen lg:grid-cols-2">
      <div className="relative hidden flex-col justify-between overflow-hidden bg-brand-900 p-10 text-white lg:flex">
        <div
          className="pointer-events-none absolute inset-0 opacity-25"
          style={{
            backgroundImage:
              'radial-gradient(circle at 15% 20%, #a5b4fc 0, transparent 40%), radial-gradient(circle at 85% 80%, #34d399 0, transparent 45%)',
          }}
          aria-hidden="true"
        />
        <Link to="/" className="relative flex items-center gap-3">
          <span className="flex h-10 w-10 items-center justify-center rounded-xl bg-white/15 font-display text-lg font-bold">
            S
          </span>
          <span className="font-display text-xl font-semibold">Smart Library</span>
        </Link>
        <div className="relative max-w-md">
          <h1 className="font-display text-4xl font-semibold leading-tight">
            The right book, before you know its title.
          </h1>
          <p className="mt-4 text-sm text-brand-100">
            Smart search, waitlists with holds, fines that explain themselves and acquisition advice backed by
            twelve months of borrowing data.
          </p>
          <ul className="mt-8 space-y-3 text-sm text-brand-100">
            {[
              'Natural-language catalogue search',
              'Reservation queue with 24-hour holds',
              'Personalised recommendations with reasons',
              'Overdue risk list and demand forecasts',
            ].map((item) => (
              <li key={item} className="flex items-center gap-2">
                <Icon name="sparkle" className="h-4 w-4 text-brand-300" />
                {item}
              </li>
            ))}
          </ul>
        </div>
        <p className="relative text-xs text-brand-200/80">Final year project · Spring Boot · React · MySQL</p>
      </div>

      <div className="flex items-center justify-center px-4 py-12 sm:px-8">
        <div className="w-full max-w-md">
          <div className="mb-8 lg:hidden">
            <Link to="/" className="flex items-center gap-2 text-ink-900">
              <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-brand-700 font-display text-white">
                S
              </span>
              <span className="font-display text-lg font-semibold">Smart Library</span>
            </Link>
          </div>
          <h1 className="text-3xl font-semibold text-ink-900">Welcome back</h1>
          <p className="mt-2 text-sm text-ink-500">
            Students, librarians and administrators use the same sign-in.
          </p>

          <form onSubmit={submit} className="mt-8 space-y-4">
            <div>
              <label className="label" htmlFor="email">
                Email
              </label>
              <input
                id="email"
                type="email"
                className="input"
                autoComplete="email"
                required
                value={form.email}
                onChange={(event) => setForm({ ...form, email: event.target.value })}
                placeholder="you@student.slms.local"
              />
            </div>
            <div>
              <label className="label" htmlFor="password">
                Password
              </label>
              <input
                id="password"
                type="password"
                className="input"
                autoComplete="current-password"
                required
                value={form.password}
                onChange={(event) => setForm({ ...form, password: event.target.value })}
                placeholder="••••••••"
              />
            </div>
            {error && (
              <p role="alert" className="rounded-xl border border-rose-200 bg-rose-50 px-3.5 py-2.5 text-sm text-rose-800">
                {error}
              </p>
            )}
            <button type="submit" className="btn-primary w-full" disabled={busy}>
              {busy ? 'Signing in…' : 'Sign in'}
              {!busy && <Icon name="arrow" className="h-4 w-4" />}
            </button>
          </form>

          <div className="mt-6 rounded-xl border border-ink-100 bg-white p-4">
            <p className="text-xs font-semibold uppercase tracking-wider text-ink-400">Demo accounts</p>
            <p className="mt-1 text-xs text-ink-500">
              Password for all seeded accounts: <span className="font-mono font-semibold">password123</span>
            </p>
            <div className="mt-3 space-y-2">
              {DEMO_ACCOUNTS.map((account) => (
                <button
                  key={account.email}
                  type="button"
                  onClick={() => setForm({ email: account.email, password: 'password123' })}
                  className="flex w-full items-center justify-between rounded-lg border border-ink-100 px-3 py-2 text-left text-xs hover:border-brand-300 hover:bg-brand-50"
                >
                  <span className="font-semibold text-ink-700">{account.role}</span>
                  <span className="truncate pl-3 text-ink-500">{account.email}</span>
                </button>
              ))}
            </div>
          </div>

          <p className="mt-6 text-sm text-ink-500">
            New student?{' '}
            <Link to="/register" className="link">
              Request membership
            </Link>
          </p>
          <p className="mt-2 text-sm text-ink-500">
            <Link to="/" className="link">
              Browse the public catalogue
            </Link>
          </p>
        </div>
      </div>
    </div>
  );
}
