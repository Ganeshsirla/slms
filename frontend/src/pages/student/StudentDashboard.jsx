import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { finesApi, loansApi, recommendationsApi, reservationsApi } from '../../api/index.js';
import { errorMessage } from '../../api/client.js';
import { useAuth } from '../../auth/AuthContext.jsx';
import { useToast } from '../../components/Toast.jsx';
import Icon from '../../components/Icon.jsx';
import { Badge, EmptyState, ErrorState, PageHeader, Skeleton, StatCard } from '../../components/ui.jsx';
import { dueInfo, formatDate, money, titleCase, toneFor } from '../../utils/format.js';

export default function StudentDashboard() {
  const { user } = useAuth();
  const toast = useToast();
  const [state, setState] = useState({
    loans: [],
    reservations: [],
    fines: null,
    recommendations: null,
    loading: true,
    error: '',
  });
  const [renewing, setRenewing] = useState(null);

  const load = useCallback(async () => {
    setState((current) => ({ ...current, loading: true, error: '' }));
    try {
      const [loans, reservations, fines, recommendations] = await Promise.all([
        loansApi.myActive(),
        reservationsApi.mine(),
        finesApi.mySummary(),
        recommendationsApi.mine(),
      ]);
      setState({
        loans: loans.data,
        reservations: reservations.data,
        fines: fines.data,
        recommendations: recommendations.data,
        loading: false,
        error: '',
      });
    } catch (err) {
      setState((current) => ({ ...current, loading: false, error: errorMessage(err) }));
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  const renew = async (loan) => {
    setRenewing(loan.id);
    try {
      await loansApi.renew(loan.id);
      toast.success('Loan renewed. Due date updated.');
      await load();
    } catch (err) {
      toast.error(errorMessage(err));
    } finally {
      setRenewing(null);
    }
  };

  const { loans, reservations, fines, recommendations, loading, error } = state;
  const dueSoon = loans.filter((loan) => dueInfo(loan.dueAt).days <= 2).length;
  const member = user?.member;

  return (
    <div>
      <PageHeader
        eyebrow="Student portal"
        title={`Hello, ${user?.name?.split(' ')[0] || 'reader'}`}
        description="Your borrowed books, due dates, queue positions and picks chosen for you."
        actions={
          <Link to="/" className="btn-secondary">
            <Icon name="search" className="h-4 w-4" /> Search catalogue
          </Link>
        }
      />

      {member && (
        <div className="mb-6 flex flex-wrap items-center gap-2 text-sm">
          <Badge tone="info">{member.tier} member</Badge>
          <span className="text-ink-500">Roll {member.rollNumber}</span>
          <span className="text-ink-300">·</span>
          <span className="text-ink-500">
            {member.membershipExpiry
              ? `Valid until ${formatDate(member.membershipExpiry)}`
              : 'Membership expiry not set'}
          </span>
          {member.blocked && <Badge tone="danger">Account blocked</Badge>}
        </div>
      )}

      {error && <ErrorState message={error} onRetry={load} />}

      {fines && fines.borrowingBlocked && (
        <div className="mb-6 flex flex-col gap-2 rounded-2xl border border-rose-200 bg-rose-50 p-4 text-sm text-rose-900 sm:flex-row sm:items-center sm:justify-between">
          <p>
            <span className="font-semibold">Borrowing is blocked.</span> You have {money(fines.unpaidTotal)} in unpaid
            fines, above the {money(fines.blockedThreshold)} limit.
          </p>
          <Link to="/me/fines" className="btn-danger btn-sm">
            View fines
          </Link>
        </div>
      )}

      {loading ? (
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          {Array.from({ length: 4 }).map((_, index) => (
            <Skeleton key={index} className="h-28" />
          ))}
        </div>
      ) : (
        <>
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <StatCard label="Books on loan" value={loans.length} hint="Active loans" tone="brand" />
            <StatCard label="Due soon" value={dueSoon} hint="Within 48 hours" tone={dueSoon ? 'warning' : 'default'} />
            <StatCard label="Reservations" value={reservations.length} hint="In the queue or on hold" />
            <StatCard
              label="Unpaid fines"
              value={money(fines?.unpaidTotal || 0)}
              hint={`${fines?.unpaidCount || 0} unpaid fine(s)`}
              tone={fines?.unpaidTotal > 0 ? 'danger' : 'success'}
            />
          </div>

          <div className="mt-8 grid gap-8 lg:grid-cols-[1.4fr_1fr]">
            <section>
              <div className="mb-3 flex items-center justify-between">
                <h2 className="text-xl font-semibold text-ink-900">Currently borrowed</h2>
                <Link to="/me/loans" className="link text-sm">
                  All loans
                </Link>
              </div>
              {loans.length === 0 ? (
                <EmptyState
                  icon="▤"
                  title="No books out right now"
                  description="Search the catalogue and borrow a copy — most titles are issued instantly."
                  action={
                    <Link to="/" className="btn-primary">
                      Find a book
                    </Link>
                  }
                />
              ) : (
                <ul className="space-y-3">
                  {loans.map((loan) => {
                    const due = dueInfo(loan.dueAt);
                    return (
                      <li key={loan.id} className="card flex flex-col gap-3 p-4 sm:flex-row sm:items-center">
                        <div className="min-w-0 flex-1">
                          <Link to={`/books/${loan.bookId}`} className="font-semibold text-ink-900 hover:text-brand-700">
                            {loan.bookTitle}
                          </Link>
                          <p className="truncate text-sm text-ink-500">{loan.bookAuthors}</p>
                          <p className="mt-1 font-mono text-[11px] text-ink-400">
                            {loan.accessionNo} · due {formatDate(loan.dueAt)}
                          </p>
                        </div>
                        <div className="flex items-center gap-2">
                          <Badge tone={due.tone}>{due.label}</Badge>
                          <button
                            type="button"
                            className="btn-secondary btn-sm"
                            disabled={!loan.renewable || renewing === loan.id}
                            onClick={() => renew(loan)}
                            title={loan.renewable ? 'Renew for another loan period' : 'Not renewable'}
                          >
                            {renewing === loan.id ? 'Renewing…' : 'Renew'}
                          </button>
                        </div>
                      </li>
                    );
                  })}
                </ul>
              )}
            </section>

            <section>
              <div className="mb-3 flex items-center justify-between">
                <h2 className="text-xl font-semibold text-ink-900">Reservations</h2>
                <Link to="/me/reservations" className="link text-sm">
                  Manage
                </Link>
              </div>
              {reservations.length === 0 ? (
                <div className="card p-5 text-sm text-ink-500">
                  Nothing queued. When every copy of a title is out, you can join the waitlist from its page.
                </div>
              ) : (
                <ul className="space-y-3">
                  {reservations.map((reservation) => (
                    <li key={reservation.id} className="card p-4">
                      <div className="flex items-start justify-between gap-2">
                        <Link
                          to={`/books/${reservation.bookId}`}
                          className="font-semibold text-ink-900 hover:text-brand-700"
                        >
                          {reservation.bookTitle}
                        </Link>
                        <Badge tone={toneFor(reservation.status)}>{titleCase(reservation.status)}</Badge>
                      </div>
                      <p className="mt-1 text-xs text-ink-500">
                        {reservation.status === 'READY'
                          ? `Collect by ${formatDate(reservation.holdExpiresAt)}`
                          : `Queue position ${reservation.queuePosition}`}
                      </p>
                    </li>
                  ))}
                </ul>
              )}
            </section>
          </div>

          <section className="mt-10">
            <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
              <h2 className="text-xl font-semibold text-ink-900">Picked for you</h2>
              <Link to="/me/recommendations" className="link text-sm">
                See all with reasons
              </Link>
            </div>
            {!recommendations?.items?.length ? (
              <div className="card p-5 text-sm text-ink-500">
                Borrow a few books and the recommender will start suggesting titles.
              </div>
            ) : (
              <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
                {recommendations.items.slice(0, 3).map((item) => (
                  <Link
                    key={item.bookId}
                    to={`/books/${item.bookId}`}
                    className="card p-4 transition hover:-translate-y-0.5 hover:shadow-xl"
                  >
                    <p className="text-[11px] font-semibold uppercase tracking-wider text-brand-600">
                      {item.category || 'Catalogue'}
                    </p>
                    <h3 className="mt-1 line-clamp-2 font-semibold text-ink-900">{item.title}</h3>
                    <p className="truncate text-sm text-ink-500">{item.authors}</p>
                    <p className="mt-2 line-clamp-2 text-xs text-ink-500">{item.reason}</p>
                    <div className="mt-3 flex items-center gap-2">
                      <Badge tone={item.availableCopies > 0 ? 'success' : 'warning'}>
                        {item.availableCopies > 0 ? 'Available' : 'Waitlist'}
                      </Badge>
                      <span className="text-xs text-ink-400">score {item.score.toFixed(2)}</span>
                    </div>
                  </Link>
                ))}
              </div>
            )}
          </section>
        </>
      )}
    </div>
  );
}
