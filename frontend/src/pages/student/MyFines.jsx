import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { finesApi } from '../../api/index.js';
import { errorMessage } from '../../api/client.js';
import { Badge, EmptyState, ErrorState, PageHeader, Skeleton, StatCard } from '../../components/ui.jsx';
import { formatDate, money, titleCase, toneFor } from '../../utils/format.js';

export default function MyFines() {
  const [fines, setFines] = useState([]);
  const [summary, setSummary] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [list, totals] = await Promise.all([finesApi.mine(), finesApi.mySummary()]);
      setFines(list.data);
      setSummary(totals.data);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  return (
    <div>
      <PageHeader
        eyebrow="My library"
        title="Fines"
        description="Fines are calculated from the per-day rate and grace period set by the library — nothing is charged by hand."
      />

      {error && <ErrorState message={error} onRetry={load} />}

      {loading ? (
        <Skeleton className="h-28" />
      ) : (
        <div className="mb-8 grid gap-4 sm:grid-cols-3">
          <StatCard
            label="Unpaid"
            value={money(summary?.unpaidTotal || 0)}
            hint={`${summary?.unpaidCount || 0} unpaid fine(s)`}
            tone={summary?.unpaidTotal > 0 ? 'danger' : 'success'}
          />
          <StatCard label="Blocking limit" value={money(summary?.blockedThreshold || 0)} hint="Borrowing stops above this" />
          <StatCard
            label="Borrowing status"
            value={summary?.borrowingBlocked ? 'Blocked' : 'Allowed'}
            hint={summary?.borrowingBlocked ? 'Settle fines at the desk' : 'No unpaid fines above the limit'}
            tone={summary?.borrowingBlocked ? 'danger' : 'success'}
          />
        </div>
      )}

      {loading ? (
        <div className="space-y-3">
          {Array.from({ length: 3 }).map((_, index) => (
            <Skeleton key={index} className="h-16" />
          ))}
        </div>
      ) : fines.length === 0 ? (
        <EmptyState
          icon="✓"
          title="No fines on your account"
          description="Return books before the due date and nothing accrues. The grace period is applied automatically."
          action={
            <Link to="/me/loans" className="btn-secondary">
              View my loans
            </Link>
          }
        />
      ) : (
        <div className="overflow-x-auto rounded-2xl border border-ink-100 bg-white shadow-card scroll-thin">
          <table className="w-full min-w-[720px] border-collapse">
            <thead className="table-head">
              <tr>
                <th className="px-4 py-3">Book</th>
                <th className="px-4 py-3">Reason</th>
                <th className="px-4 py-3">Amount</th>
                <th className="px-4 py-3">Raised</th>
                <th className="px-4 py-3">Status</th>
                <th className="px-4 py-3">Note</th>
              </tr>
            </thead>
            <tbody>
              {fines.map((fine) => (
                <tr key={fine.id}>
                  <td className="table-cell font-medium text-ink-800">{fine.bookTitle}</td>
                  <td className="table-cell text-ink-500">{fine.reason}</td>
                  <td className="table-cell font-semibold">{money(fine.amount)}</td>
                  <td className="table-cell">{formatDate(fine.createdAt)}</td>
                  <td className="table-cell">
                    <Badge tone={toneFor(fine.status)}>{titleCase(fine.status)}</Badge>
                  </td>
                  <td className="table-cell text-xs text-ink-500">{fine.waiverNote || '—'}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <p className="mt-6 text-sm text-ink-500">
        Fines are settled in person at the library desk. A librarian can waive a fine with a written reason.
      </p>
    </div>
  );
}
