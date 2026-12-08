import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { reservationsApi } from '../../api/index.js';
import { errorMessage } from '../../api/client.js';
import { useToast } from '../../components/Toast.jsx';
import { Badge, EmptyState, ErrorState, Modal, PageHeader, Skeleton } from '../../components/ui.jsx';
import { formatDateTime, titleCase, toneFor } from '../../utils/format.js';

export default function MyReservations() {
  const toast = useToast();
  const [reservations, setReservations] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [cancelling, setCancelling] = useState(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const { data } = await reservationsApi.mine();
      setReservations(data);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  const cancel = async () => {
    const target = cancelling;
    setCancelling(null);
    try {
      await reservationsApi.cancel(target.id);
      toast.success('Reservation cancelled.');
      await load();
    } catch (err) {
      toast.error(errorMessage(err));
    }
  };

  return (
    <div>
      <PageHeader
        eyebrow="My library"
        title="Reservations & holds"
        description="When every copy is out, the waitlist is first come, first served. A returned copy is held for 24 hours."
      />

      {error && <ErrorState message={error} onRetry={load} />}

      {loading ? (
        <div className="space-y-3">
          {Array.from({ length: 3 }).map((_, index) => (
            <Skeleton key={index} className="h-24" />
          ))}
        </div>
      ) : reservations.length === 0 ? (
        <EmptyState
          icon="⌛"
          title="No active reservations"
          description="Find a title where every copy is on loan and choose “Join the waitlist”."
          action={
            <Link to="/" className="btn-primary">
              Browse catalogue
            </Link>
          }
        />
      ) : (
        <ul className="space-y-4">
          {reservations.map((reservation) => (
            <li key={reservation.id} className="card p-5">
              <div className="flex flex-col gap-3 sm:flex-row sm:items-start sm:justify-between">
                <div>
                  <div className="flex flex-wrap items-center gap-2">
                    <Link
                      to={`/books/${reservation.bookId}`}
                      className="text-lg font-semibold text-ink-900 hover:text-brand-700"
                    >
                      {reservation.bookTitle}
                    </Link>
                    <Badge tone={toneFor(reservation.status)}>{titleCase(reservation.status)}</Badge>
                  </div>
                  <p className="mt-1 text-sm text-ink-500">
                    Requested {formatDateTime(reservation.requestedAt)}
                  </p>
                  {reservation.status === 'PENDING' && (
                    <p className="mt-2 text-sm text-ink-700">
                      Queue position <span className="font-semibold">{reservation.queuePosition}</span> ·{' '}
                      {reservation.queuePosition === 1
                        ? 'You are next in line.'
                        : `${reservation.queuePosition - 1} member(s) ahead of you.`}
                    </p>
                  )}
                  {reservation.status === 'READY' && (
                    <div className="mt-2 rounded-xl border border-emerald-200 bg-emerald-50 px-3 py-2 text-sm text-emerald-900">
                      <p className="font-semibold">Your copy is ready.</p>
                      <p>Collect it before {formatDateTime(reservation.holdExpiresAt)}, or it passes to the next member.</p>
                    </div>
                  )}
                </div>
                <div className="flex gap-2">
                  {reservation.status === 'READY' && (
                    <Link to={`/books/${reservation.bookId}`} className="btn-primary btn-sm">
                      Borrow now
                    </Link>
                  )}
                  <button type="button" className="btn-secondary btn-sm" onClick={() => setCancelling(reservation)}>
                    Cancel
                  </button>
                </div>
              </div>
            </li>
          ))}
        </ul>
      )}

      <Modal
        open={Boolean(cancelling)}
        onClose={() => setCancelling(null)}
        title="Cancel this reservation?"
        description={cancelling ? `You will lose your place in the queue for “${cancelling.bookTitle}”.` : ''}
        footer={
          <>
            <button type="button" className="btn-secondary" onClick={() => setCancelling(null)}>
              Keep it
            </button>
            <button type="button" className="btn-danger" onClick={cancel}>
              Cancel reservation
            </button>
          </>
        }
      />
    </div>
  );
}
