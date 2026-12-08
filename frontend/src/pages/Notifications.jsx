import { useCallback, useEffect, useState } from 'react';
import { notificationsApi } from '../api/index.js';
import { errorMessage } from '../api/client.js';
import { useToast } from '../components/Toast.jsx';
import { Badge, EmptyState, ErrorState, PageHeader, Pagination, Skeleton } from '../components/ui.jsx';
import { formatDateTime, titleCase } from '../utils/format.js';

const toneByType = {
  OVERDUE: 'danger',
  FINE_ADDED: 'danger',
  RESERVATION_AVAILABLE: 'success',
  ACCOUNT_APPROVED: 'success',
  DUE_SOON: 'warning',
  RESERVATION_EXPIRED: 'warning',
  NUDGE: 'warning',
  LOAN_ISSUED: 'info',
  FINE_SETTLED: 'info',
};

export default function Notifications() {
  const toast = useToast();
  const [data, setData] = useState(null);
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const { data: result } = await notificationsApi.list({ page, size: 20 });
      setData(result);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setLoading(false);
    }
  }, [page]);

  useEffect(() => {
    load();
  }, [load]);

  const markRead = async (notification) => {
    if (notification.readAt) return;
    try {
      await notificationsApi.markRead(notification.id);
      await load();
    } catch (err) {
      toast.error(errorMessage(err));
    }
  };

  const markAll = async () => {
    try {
      const { data: result } = await notificationsApi.markAll();
      toast.success(result.message);
      await load();
    } catch (err) {
      toast.error(errorMessage(err));
    }
  };

  return (
    <div>
      <PageHeader
        eyebrow="Inbox"
        title="Notifications"
        description="Reservation holds, due-date reminders, overdue notices and fines — delivered in-app and by email."
        actions={
          <button type="button" className="btn-secondary" onClick={markAll}>
            Mark all as read
          </button>
        }
      />

      {error && <ErrorState message={error} onRetry={load} />}

      {loading ? (
        <div className="space-y-3">
          {Array.from({ length: 5 }).map((_, index) => (
            <Skeleton key={index} className="h-20" />
          ))}
        </div>
      ) : !data?.content?.length ? (
        <EmptyState icon="◔" title="Nothing here yet" description="Library activity addressed to you appears here." />
      ) : (
        <>
          <ul className="space-y-3">
            {data.content.map((notification) => (
              <li
                key={notification.id}
                className={`card p-4 ${notification.readAt ? 'opacity-70' : 'border-l-4 border-l-brand-500'}`}
              >
                <div className="flex flex-col gap-2 sm:flex-row sm:items-start sm:justify-between">
                  <div>
                    <div className="flex flex-wrap items-center gap-2">
                      <Badge tone={toneByType[notification.type] || 'neutral'}>
                        {titleCase(notification.type)}
                      </Badge>
                      {!notification.readAt && <span className="text-[11px] font-semibold text-brand-700">NEW</span>}
                    </div>
                    <p className="mt-2 text-sm text-ink-700">{notification.message}</p>
                    <p className="mt-1 text-xs text-ink-400">{formatDateTime(notification.createdAt)}</p>
                  </div>
                  {!notification.readAt && (
                    <button
                      type="button"
                      className="btn-ghost btn-sm shrink-0"
                      onClick={() => markRead(notification)}
                    >
                      Mark read
                    </button>
                  )}
                </div>
              </li>
            ))}
          </ul>
          <Pagination page={data.page} totalPages={data.totalPages} onChange={setPage} />
        </>
      )}
    </div>
  );
}
