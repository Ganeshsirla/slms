import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { loansApi } from '../../api/index.js';
import { errorMessage } from '../../api/client.js';
import { useToast } from '../../components/Toast.jsx';
import { Badge, EmptyState, ErrorState, PageHeader, Skeleton } from '../../components/ui.jsx';
import { dueInfo, formatDate, money, titleCase, toneFor } from '../../utils/format.js';

export default function MyLoans() {
  const toast = useToast();
  const [loans, setLoans] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const { data } = await loansApi.mine();
      setLoans(data);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  const renew = async (loan) => {
    setBusy(loan.id);
    try {
      await loansApi.renew(loan.id);
      toast.success('Renewed. Please check the new due date.');
      await load();
    } catch (err) {
      toast.error(errorMessage(err));
    } finally {
      setBusy(null);
    }
  };

  const active = loans.filter((loan) => loan.status !== 'RETURNED');

  return (
    <div>
      <PageHeader
        eyebrow="My library"
        title="Loan history"
        description="Everything you have borrowed, what is still out, and renewal status."
        actions={
          <Link to="/" className="btn-secondary">
            Borrow another
          </Link>
        }
      />

      {error && <ErrorState message={error} onRetry={load} />}

      {loading ? (
        <div className="space-y-3">
          {Array.from({ length: 5 }).map((_, index) => (
            <Skeleton key={index} className="h-16" />
          ))}
        </div>
      ) : active.length === 0 && loans.length === 0 ? (
        <EmptyState
          icon="▤"
          title="You have not borrowed anything yet"
          description="Your borrowed titles, due dates and returned history will appear here."
          action={
            <Link to="/" className="btn-primary">
              Browse the catalogue
            </Link>
          }
        />
      ) : (
        <>
          <section className="mb-10">
            <h2 className="mb-3 text-xl font-semibold text-ink-900">Open loans</h2>
            {active.length === 0 ? (
              <div className="card p-5 text-sm text-ink-500">Nothing currently borrowed.</div>
            ) : (
              <div className="overflow-x-auto rounded-2xl border border-ink-100 bg-white shadow-card scroll-thin">
                <table className="w-full min-w-[760px] border-collapse">
                  <thead className="table-head">
                    <tr>
                      <th className="px-4 py-3">Book</th>
                      <th className="px-4 py-3">Copy</th>
                      <th className="px-4 py-3">Issued</th>
                      <th className="px-4 py-3">Due</th>
                      <th className="px-4 py-3">Fine accruing</th>
                      <th className="px-4 py-3 text-right">Action</th>
                    </tr>
                  </thead>
                  <tbody>
                    {active.map((loan) => {
                      const due = dueInfo(loan.dueAt);
                      return (
                        <tr key={loan.id}>
                          <td className="table-cell">
                            <Link to={`/books/${loan.bookId}`} className="font-semibold text-ink-900 hover:text-brand-700">
                              {loan.bookTitle}
                            </Link>
                            <p className="text-xs text-ink-400">{loan.bookAuthors}</p>
                          </td>
                          <td className="table-cell font-mono text-xs">{loan.accessionNo}</td>
                          <td className="table-cell">{formatDate(loan.issuedAt)}</td>
                          <td className="table-cell">
                            <p>{formatDate(loan.dueAt)}</p>
                            <Badge tone={due.tone}>{due.label}</Badge>
                          </td>
                          <td className="table-cell">{money(loan.accruingFine)}</td>
                          <td className="table-cell text-right">
                            <button
                              type="button"
                              className="btn-secondary btn-sm"
                              disabled={!loan.renewable || busy === loan.id}
                              onClick={() => renew(loan)}
                            >
                              {busy === loan.id ? 'Renewing…' : loan.renewable ? 'Renew' : 'Not renewable'}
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

          <section>
            <h2 className="mb-3 text-xl font-semibold text-ink-900">Returned</h2>
            {loans.filter((loan) => loan.status === 'RETURNED').length === 0 ? (
              <div className="card p-5 text-sm text-ink-500">No returned loans yet.</div>
            ) : (
              <div className="overflow-x-auto rounded-2xl border border-ink-100 bg-white shadow-card scroll-thin">
                <table className="w-full min-w-[640px] border-collapse">
                  <thead className="table-head">
                    <tr>
                      <th className="px-4 py-3">Book</th>
                      <th className="px-4 py-3">Issued</th>
                      <th className="px-4 py-3">Returned</th>
                      <th className="px-4 py-3">Renewals</th>
                      <th className="px-4 py-3">Status</th>
                    </tr>
                  </thead>
                  <tbody>
                    {loans
                      .filter((loan) => loan.status === 'RETURNED')
                      .map((loan) => (
                        <tr key={loan.id}>
                          <td className="table-cell">
                            <Link to={`/books/${loan.bookId}`} className="font-medium text-ink-800 hover:text-brand-700">
                              {loan.bookTitle}
                            </Link>
                          </td>
                          <td className="table-cell">{formatDate(loan.issuedAt)}</td>
                          <td className="table-cell">
                            {formatDate(loan.returnedAt)}
                            {loan.overdueDays > 0 && (
                              <span className="ml-2 text-xs font-medium text-rose-600">
                                {loan.overdueDays}d late
                              </span>
                            )}
                          </td>
                          <td className="table-cell">{loan.renewCount}</td>
                          <td className="table-cell">
                            <Badge tone={toneFor(loan.status)}>{titleCase(loan.status)}</Badge>
                          </td>
                        </tr>
                      ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>
        </>
      )}
    </div>
  );
}
