import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Bar,
  BarChart,
  CartesianGrid,
  Cell,
  Legend,
  Line,
  LineChart,
  Pie,
  PieChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import { adminApi } from '../../api/index.js';
import { errorMessage } from '../../api/client.js';
import { useToast } from '../../components/Toast.jsx';
import {
  Badge,
  EmptyState,
  ErrorState,
  Field,
  FullPageLoader,
  Modal,
  PageHeader,
  StatCard,
} from '../../components/ui.jsx';
import { dueInfo, formatDate, money, titleCase, toneFor } from '../../utils/format.js';

const PIE_COLORS = ['#4338ca', '#0d9488', '#d97706', '#be123c', '#7c3aed', '#0369a1', '#4d7c0f'];

export default function StaffDashboard() {
  const toast = useToast();
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [nudge, setNudge] = useState(null);
  const [nudgeMessage, setNudgeMessage] = useState('');
  const [busy, setBusy] = useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const { data: dashboard } = await adminApi.dashboard();
      setData(dashboard);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  const openNudge = (loan) => {
    setNudge(loan);
    setNudgeMessage(
      `Reminder: "${loan.bookTitle}" was due on ${formatDate(loan.dueAt)}. Please return or renew it.`,
    );
  };

  const sendNudge = async () => {
    if (!nudge) return;
    setBusy(true);
    try {
      const { data: result } = await adminApi.nudge(nudge.id, nudgeMessage);
      toast.success(result.message);
      setNudge(null);
    } catch (err) {
      toast.error(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  if (loading) return <FullPageLoader label="Building the dashboard…" />;
  if (error) return <ErrorState message={error} onRetry={load} />;
  if (!data) return null;

  const { stats, monthlyLoans, topBooks, categoryDistribution, atRisk, acquisitions } = data;
  const hasTrend = monthlyLoans.some((point) => point.value > 0);

  return (
    <div>
      <PageHeader
        eyebrow="Operations"
        title="Library at a glance"
        description="Today's circulation, overdue exposure, the risk list and what to buy next."
        actions={
          <>
            <Link to="/staff/circulation" className="btn-primary">
              Issue a book
            </Link>
            <button type="button" onClick={load} className="btn-secondary">
              Refresh
            </button>
          </>
        }
      />

      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <StatCard label="Loans issued today" value={stats.loansIssuedToday} hint="All statuses" tone="brand" />
        <StatCard label="Overdue loans" value={stats.overdueLoans} hint="Past due, still out" tone={stats.overdueLoans ? 'danger' : 'success'} />
        <StatCard label="Active members" value={stats.activeMembers} hint={`${stats.pendingApprovals} awaiting approval`} />
        <StatCard label="Fines collected" value={money(stats.finesCollectedThisMonth)} hint="This month" tone="success" />
      </div>

      <div className="mt-4 grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <StatCard label="Titles" value={stats.totalBooks} hint={`${stats.totalCopies} physical copies`} />
        <StatCard label="Available copies" value={stats.availableCopies} hint="On the shelf now" />
        <StatCard label="Reservations" value={stats.pendingReservations} hint="Members in queues" tone={stats.pendingReservations ? 'warning' : 'default'} />
        <StatCard label="High-risk loans" value={stats.highRiskLoans} hint="Model probability ≥ 0.66" tone={stats.highRiskLoans ? 'danger' : 'success'} />
      </div>

      <div className="mt-8 grid gap-6 lg:grid-cols-2">
        <section className="card p-5">
          <div className="mb-4 flex items-center justify-between">
            <div>
              <h2 className="text-lg font-semibold text-ink-900">Monthly borrowing</h2>
              <p className="text-xs text-ink-500">Loans issued per month, last 12 months</p>
            </div>
            <Badge tone="info">{monthlyLoans.reduce((sum, point) => sum + point.value, 0)} total</Badge>
          </div>
          <div className="h-64">
            {hasTrend ? (
              <ResponsiveContainer width="100%" height="100%">
                <LineChart data={monthlyLoans} margin={{ top: 5, right: 10, left: -20, bottom: 0 }}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#eceef1" />
                  <XAxis dataKey="label" tick={{ fontSize: 11, fill: '#8b95a5' }} />
                  <YAxis allowDecimals={false} tick={{ fontSize: 11, fill: '#8b95a5' }} />
                  <Tooltip contentStyle={{ borderRadius: 12, borderColor: '#eceef1', fontSize: 12 }} />
                  <Line type="monotone" dataKey="value" name="Loans" stroke="#4338ca" strokeWidth={2.5} dot={{ r: 2 }} activeDot={{ r: 4 }} />
                </LineChart>
              </ResponsiveContainer>
            ) : (
              <EmptyState title="No loans yet" description="Issue a book to start the trend." />
            )}
          </div>
        </section>

        <section className="card p-5">
          <div className="mb-4">
            <h2 className="text-lg font-semibold text-ink-900">Most borrowed titles</h2>
            <p className="text-xs text-ink-500">Top 10 by loans in the last 12 months</p>
          </div>
          <div className="h-64">
            {topBooks.length ? (
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={topBooks} layout="vertical" margin={{ top: 0, right: 20, left: 10, bottom: 0 }}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#eceef1" horizontal={false} />
                  <XAxis type="number" allowDecimals={false} tick={{ fontSize: 11, fill: '#8b95a5' }} />
                  <YAxis
                    type="category"
                    dataKey="title"
                    width={150}
                    tick={{ fontSize: 10, fill: '#545d6b' }}
                    tickFormatter={(value) => (value.length > 24 ? `${value.slice(0, 24)}…` : value)}
                  />
                  <Tooltip contentStyle={{ borderRadius: 12, borderColor: '#eceef1', fontSize: 12 }} />
                  <Bar dataKey="loans" name="Loans" fill="#0d9488" radius={[0, 6, 6, 0]} barSize={12} />
                </BarChart>
              </ResponsiveContainer>
            ) : (
              <EmptyState title="No circulation data" description="Charts fill in as books are borrowed." />
            )}
          </div>
        </section>
      </div>

      <div className="mt-6 grid gap-6 lg:grid-cols-[1fr_1.2fr]">
        <section className="card p-5">
          <h2 className="text-lg font-semibold text-ink-900">Collection by category</h2>
          <p className="text-xs text-ink-500">Physical copies, with loans in the last year</p>
          <div className="mt-2 h-64">
            <ResponsiveContainer width="100%" height="100%">
              <PieChart>
                <Pie
                  data={categoryDistribution}
                  dataKey="copies"
                  nameKey="category"
                  innerRadius={50}
                  outerRadius={85}
                  paddingAngle={2}
                >
                  {categoryDistribution.map((slice, index) => (
                    <Cell key={slice.category} fill={PIE_COLORS[index % PIE_COLORS.length]} />
                  ))}
                </Pie>
                <Legend wrapperStyle={{ fontSize: 11 }} />
                <Tooltip contentStyle={{ borderRadius: 12, borderColor: '#eceef1', fontSize: 12 }} />
              </PieChart>
            </ResponsiveContainer>
          </div>
        </section>

        <section className="card p-5">
          <div className="flex items-center justify-between">
            <div>
              <h2 className="text-lg font-semibold text-ink-900">Acquisition advice</h2>
              <p className="text-xs text-ink-500">{acquisitions.method}</p>
            </div>
            <Badge tone="info">12-month model</Badge>
          </div>

          {acquisitions.buyMore.length === 0 && acquisitions.weeding.length === 0 && (
            <p className="mt-4 rounded-xl bg-ink-50 p-3 text-sm text-ink-600">
              Demand is steady across categories — no action recommended this month.
            </p>
          )}

          <div className="mt-4 space-y-3">
            {acquisitions.buyMore.map((line) => (
              <div key={line} className="flex items-start gap-3 rounded-xl border border-emerald-100 bg-emerald-50/60 p-3">
                <Badge tone="success">Buy more</Badge>
                <p className="text-sm text-emerald-900">{line}</p>
              </div>
            ))}
            {acquisitions.weeding.map((line) => (
              <div key={line} className="flex items-start gap-3 rounded-xl border border-amber-100 bg-amber-50/60 p-3">
                <Badge tone="warning">Review</Badge>
                <p className="text-sm text-amber-900">{line}</p>
              </div>
            ))}
          </div>

          <div className="mt-5 max-h-48 space-y-2 overflow-y-auto pr-1">
            {acquisitions.categories.slice(0, 6).map((category) => (
              <div key={category.category} className="rounded-lg border border-ink-100 px-3 py-2 text-xs">
                <div className="flex items-center justify-between gap-2">
                  <span className="font-semibold text-ink-800">{category.category}</span>
                  <Badge tone={toneFor(category.action)}>{titleCase(category.action)}</Badge>
                </div>
                <p className="mt-1 text-ink-500">{category.explanation}</p>
              </div>
            ))}
          </div>
        </section>
      </div>

      <section className="mt-8">
        <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
          <div>
            <h2 className="text-xl font-semibold text-ink-900">At-risk loans</h2>
            <p className="text-sm text-ink-500">
              Logistic-regression score from days borrowed, late returns, active loans, tier and unpaid fines. Worst
              first.
            </p>
          </div>
          <Link to="/staff/circulation" className="btn-secondary btn-sm">
            Open circulation
          </Link>
        </div>

        {atRisk.length === 0 ? (
          <div className="card p-5 text-sm text-ink-500">No open loans to score.</div>
        ) : (
          <div className="overflow-x-auto rounded-2xl border border-ink-100 bg-white shadow-card scroll-thin">
            <table className="w-full min-w-[860px] border-collapse">
              <thead className="table-head">
                <tr>
                  <th className="px-4 py-3">Member</th>
                  <th className="px-4 py-3">Book</th>
                  <th className="px-4 py-3">Due</th>
                  <th className="px-4 py-3">Probability</th>
                  <th className="px-4 py-3">Band</th>
                  <th className="px-4 py-3 text-right">Action</th>
                </tr>
              </thead>
              <tbody>
                {atRisk.map((loan) => {
                  const due = dueInfo(loan.dueAt);
                  return (
                    <tr key={loan.id}>
                      <td className="table-cell">
                        <p className="font-semibold text-ink-800">{loan.memberName}</p>
                        <p className="text-xs text-ink-400">{loan.rollNumber}</p>
                      </td>
                      <td className="table-cell">
                        <p className="max-w-[240px] truncate">{loan.bookTitle}</p>
                        <p className="font-mono text-[11px] text-ink-400">{loan.accessionNo}</p>
                      </td>
                      <td className="table-cell">
                        <p>{formatDate(loan.dueAt)}</p>
                        <Badge tone={due.tone}>{due.label}</Badge>
                      </td>
                      <td className="table-cell">
                        <div className="flex items-center gap-2">
                          <span className="h-1.5 w-16 overflow-hidden rounded-full bg-ink-100">
                            <span
                              className={`block h-full rounded-full ${
                                loan.riskScore >= 0.66 ? 'bg-rose-500' : loan.riskScore >= 0.33 ? 'bg-amber-500' : 'bg-emerald-500'
                              }`}
                              style={{ width: `${Math.round((loan.riskScore || 0) * 100)}%` }}
                            />
                          </span>
                          <span className="font-mono text-xs">{((loan.riskScore || 0) * 100).toFixed(0)}%</span>
                        </div>
                      </td>
                      <td className="table-cell">
                        <Badge tone={toneFor(loan.riskBand)}>{titleCase(loan.riskBand || 'LOW')}</Badge>
                      </td>
                      <td className="table-cell text-right">
                        <button type="button" className="btn-secondary btn-sm" onClick={() => openNudge(loan)}>
                          Send nudge
                        </button>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </section>

      <Modal
        open={Boolean(nudge)}
        onClose={() => setNudge(null)}
        title="Send a reminder"
        description={nudge ? `${nudge.memberName} · ${nudge.bookTitle}` : ''}
        footer={
          <>
            <button type="button" className="btn-secondary" onClick={() => setNudge(null)}>
              Cancel
            </button>
            <button type="button" className="btn-primary" onClick={sendNudge} disabled={busy}>
              {busy ? 'Sending…' : 'Send in-app + email'}
            </button>
          </>
        }
      >
        <Field label="Message" htmlFor="nudge-message">
          <textarea
            id="nudge-message"
            className="input min-h-28"
            maxLength={500}
            value={nudgeMessage}
            onChange={(event) => setNudgeMessage(event.target.value)}
          />
        </Field>
      </Modal>
    </div>
  );
}
