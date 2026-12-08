import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext.jsx';
import { errorMessage } from '../api/client.js';

const initialForm = {
  name: '',
  email: '',
  password: '',
  rollNumber: '',
  department: '',
  studyYear: '1',
  tier: 'UG',
};

export default function Register() {
  const { register } = useAuth();
  const [form, setForm] = useState(initialForm);
  const [error, setError] = useState('');
  const [done, setDone] = useState('');
  const [busy, setBusy] = useState(false);

  const update = (patch) => setForm((current) => ({ ...current, ...patch }));

  const submit = async (event) => {
    event.preventDefault();
    setError('');
    setBusy(true);
    try {
      const { data } = await register({
        name: form.name,
        email: form.email,
        password: form.password,
        rollNumber: form.rollNumber,
        department: form.department,
        studyYear: form.studyYear ? Number(form.studyYear) : null,
        tier: form.tier,
      });
      setDone(data.message);
      setForm(initialForm);
    } catch (err) {
      setError(errorMessage(err, 'Could not submit your registration.'));
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="flex min-h-screen items-center justify-center px-4 py-12">
      <div className="w-full max-w-xl">
        <Link to="/" className="mb-8 flex items-center gap-2 text-ink-900">
          <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-brand-700 font-display text-white">
            S
          </span>
          <span className="font-display text-lg font-semibold">Smart Library</span>
        </Link>

        {done ? (
          <div className="card p-8 text-center">
            <div className="mx-auto mb-4 flex h-14 w-14 items-center justify-center rounded-full bg-emerald-50 text-2xl text-emerald-600">
              ✓
            </div>
            <h1 className="text-2xl font-semibold text-ink-900">Request submitted</h1>
            <p className="mt-2 text-sm text-ink-600">{done}</p>
            <p className="mt-1 text-sm text-ink-500">
              A librarian approves new memberships from the staff console. You can sign in as soon as your account
              is active.
            </p>
            <div className="mt-6 flex justify-center gap-3">
              <Link to="/login" className="btn-primary">
                Go to sign in
              </Link>
              <Link to="/" className="btn-secondary">
                Browse catalogue
              </Link>
            </div>
          </div>
        ) : (
          <>
            <h1 className="text-3xl font-semibold text-ink-900">Request library membership</h1>
            <p className="mt-2 text-sm text-ink-500">
              Fill in your details. A librarian reviews every request before the account is activated.
            </p>

            <form onSubmit={submit} className="card mt-6 space-y-4 p-6">
              <div className="grid gap-4 sm:grid-cols-2">
                <div>
                  <label className="label" htmlFor="name">
                    Full name
                  </label>
                  <input
                    id="name"
                    className="input"
                    required
                    value={form.name}
                    onChange={(event) => update({ name: event.target.value })}
                  />
                </div>
                <div>
                  <label className="label" htmlFor="roll">
                    Roll number
                  </label>
                  <input
                    id="roll"
                    className="input"
                    required
                    value={form.rollNumber}
                    onChange={(event) => update({ rollNumber: event.target.value })}
                    placeholder="2026CSE001"
                  />
                </div>
              </div>
              <div>
                <label className="label" htmlFor="email">
                  Email
                </label>
                <input
                  id="email"
                  type="email"
                  className="input"
                  required
                  value={form.email}
                  onChange={(event) => update({ email: event.target.value })}
                  placeholder="you@student.college.edu"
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
                  required
                  minLength={8}
                  autoComplete="new-password"
                  value={form.password}
                  onChange={(event) => update({ password: event.target.value })}
                />
                <p className="mt-1 text-xs text-ink-400">At least 8 characters. Stored as a BCrypt hash.</p>
              </div>
              <div className="grid gap-4 sm:grid-cols-3">
                <div>
                  <label className="label" htmlFor="department">
                    Department
                  </label>
                  <input
                    id="department"
                    className="input"
                    required
                    value={form.department}
                    onChange={(event) => update({ department: event.target.value })}
                    placeholder="Computer Science"
                  />
                </div>
                <div>
                  <label className="label" htmlFor="year">
                    Year
                  </label>
                  <select
                    id="year"
                    className="input"
                    value={form.studyYear}
                    onChange={(event) => update({ studyYear: event.target.value })}
                  >
                    {[1, 2, 3, 4, 5, 6].map((year) => (
                      <option key={year} value={year}>
                        Year {year}
                      </option>
                    ))}
                  </select>
                </div>
                <div>
                  <label className="label" htmlFor="tier">
                    Membership
                  </label>
                  <select
                    id="tier"
                    className="input"
                    value={form.tier}
                    onChange={(event) => update({ tier: event.target.value })}
                  >
                    <option value="UG">UG · 3 books / 14 days</option>
                    <option value="PG">PG · 5 books / 21 days</option>
                    <option value="FACULTY">Faculty · 10 books / 30 days</option>
                  </select>
                </div>
              </div>

              {error && (
                <p role="alert" className="rounded-xl border border-rose-200 bg-rose-50 px-3.5 py-2.5 text-sm text-rose-800">
                  {error}
                </p>
              )}

              <button type="submit" className="btn-primary w-full" disabled={busy}>
                {busy ? 'Submitting…' : 'Submit membership request'}
              </button>
            </form>

            <p className="mt-4 text-center text-sm text-ink-500">
              Already a member?{' '}
              <Link to="/login" className="link">
                Sign in
              </Link>
            </p>
          </>
        )}
      </div>
    </div>
  );
}
