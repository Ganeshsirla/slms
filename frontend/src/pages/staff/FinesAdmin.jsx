import { useCallback, useEffect, useState } from 'react';
import { finesApi } from '../../api/index.js';
import { errorMessage } from '../../api/client.js';
import { useToast } from '../../components/Toast.jsx';
import {
  Badge,
  EmptyState,
  ErrorState,
  Field,
  Modal,
  PageHeader,
  Pagination,
  Skeleton,
} from '../../components/ui.jsx';
import { formatDate, money, titleCase, toneFor } from '../../utils/format.js';

export default function FinesAdmin() {
  const toast = useToast();
  const [status, setStatus] = useState('UNPAID');
  const [page, setPage] = useState(0);
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [settling, setSettling] = useState(null);
  const [method, setMethod] = useState('Cash');
  const [waiving, setWaiving] = useState(null);
  const [note, setNote] = useState('');
  const [busy, setBusy] = useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const { data: result } = await finesApi.list({ status: status || undefined, page, size: 15 });
      setData(result);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setLoading(false);
    }
  }, [status, page]);

  useEffect(() => {
    load();
  }, [load]);

  const settle = async () => {
    if (!settling) return;
    setBusy(true);
    try {
      await finesApi.settle(settling.id, method);
      toast.success(`Fine settled (${method}).`);
      setSettling(null);
      await load();
    } catch (err) {
      toast.error(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const waive = async () => {
    if (!waiving) return;
    if (note.trim().length < 3) {
      toast.error('A written reason is required to waive a fine.');
      return;
    }
    setBusy(true);
    try {
      await finesApi.waive(waiving.id, note.trim());
      toast.success('Fine waived and the member notified.');
      setWaiving(null);
      setNote('');
      await load();
    } catch (err) {
      toast.error(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  return (
    <div>
      <PageHeader
        eyebrow="Accounts"
        title="Fines ledger"
        description="Fines are computed at return time from the configured rate and grace period. Waivers require a reason."
      />

      <div className="card mb-6 flex flex-col gap-3 p-4 sm:flex-row sm:items-end">
        <div className="sm:w-56">
          <label className="label" htmlFor="fine-status">
            Status
          </label>
          <select
            id="fine-status"
            className="input"
            value={status}
            onChange={(event) => {
              setStatus(event.target.value);
              setPage(0);
            }}
          >
            <option value="UNPAID">Unpaid</option>
            <option value="PAID">Paid</option>
            <option value="WAIVED">Waived</option>
            <option value="">All</option>
          </select>
        </div>
        <button type="button" className="btn-secondary" onClick={load}>
          Refresh
        </button>
      </div>

      {error && <ErrorState message={error} onRetry={load} />}

      {loading ? (
        <div className="space-y-3">
          {Array.from({ length: 5 }).map((_, index) => (
            <Skeleton key={index} className="h-16" />
          ))}
        </div>
      ) : !data?.content?.length ? (
        <EmptyState icon="₹" title="No fines in this view" description="Late returns beyond the grace period appear here." />
      ) : (
        <>
          <div className="overflow-x-auto rounded-2xl border border-ink-100 bg-white shadow-card scroll-thin">
            <table className="w-full min-w-[900px] border-collapse">
              <thead className="table-head">
                <tr>
                  <th className="px-4 py-3">Member</th>
                  <th className="px-4 py-3">Book</th>
                  <th className="px-4 py-3">Reason</th>
                  <th className="px-4 py-3">Amount</th>
                  <th className="px-4 py-3">Raised</th>
                  <th className="px-4 py-3">Status</th>
                  <th className="px-4 py-3 text-right">Actions</th>
                </tr>
              </thead>
              <tbody>
                {data.content.map((fine) => (
                  <tr key={fine.id}>
                    <td className="table-cell">
                      <p className="font-semibold text-ink-800">{fine.memberName}</p>
                      <p className="text-xs text-ink-400">{fine.rollNumber}</p>
                    </td>
                    <td className="table-cell max-w-[220px] truncate">{fine.bookTitle}</td>
                    <td className="table-cell text-xs text-ink-500">{fine.reason}</td>
                    <td className="table-cell font-semibold">{money(fine.amount)}</td>
                    <td className="table-cell">{formatDate(fine.createdAt)}</td>
                    <td className="table-cell">
                      <Badge tone={toneFor(fine.status)}>{titleCase(fine.status)}</Badge>
                      {fine.waiverNote && <p className="mt-1 text-[11px] text-ink-400">{fine.waiverNote}</p>}
                    </td>
                    <td className="table-cell">
                      {fine.status === 'UNPAID' ? (
                        <div className="flex justify-end gap-1.5">
                          <button type="button" className="btn-primary btn-sm" onClick={() => { setSettling(fine); setMethod('Cash'); }}>
                            Settle
                          </button>
                          <button type="button" className="btn-ghost btn-sm" onClick={() => { setWaiving(fine); setNote(''); }}>
                            Waive
                          </button>
                        </div>
                      ) : (
                        <p className="text-right text-xs text-ink-400">{formatDate(fine.settledAt)}</p>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <Pagination page={data.page} totalPages={data.totalPages} onChange={setPage} />
        </>
      )}

      <Modal
        open={Boolean(settling)}
        onClose={() => setSettling(null)}
        title="Settle fine"
        description={settling ? `${settling.memberName} · ${money(settling.amount)}` : ''}
        footer={
          <>
            <button type="button" className="btn-secondary" onClick={() => setSettling(null)}>
              Cancel
            </button>
            <button type="button" className="btn-primary" onClick={settle} disabled={busy}>
              {busy ? 'Saving…' : 'Confirm payment'}
            </button>
          </>
        }
      >
        <Field label="Payment method" htmlFor="settle-method">
          <select id="settle-method" className="input" value={method} onChange={(event) => setMethod(event.target.value)}>
            <option>Cash</option>
            <option>UPI</option>
            <option>Card</option>
            <option>Bank transfer</option>
          </select>
        </Field>
      </Modal>

      <Modal
        open={Boolean(waiving)}
        onClose={() => setWaiving(null)}
        title="Waive fine"
        description={waiving ? `${waiving.memberName} · ${money(waiving.amount)}` : ''}
        footer={
          <>
            <button type="button" className="btn-secondary" onClick={() => setWaiving(null)}>
              Cancel
            </button>
            <button type="button" className="btn-danger" onClick={waive} disabled={busy}>
              {busy ? 'Saving…' : 'Waive fine'}
            </button>
          </>
        }
      >
        <Field label="Reason (required)" htmlFor="waive-note" hint="Stored in the audit log and shown to the member.">
          <textarea
            id="waive-note"
            className="input min-h-24"
            maxLength={500}
            value={note}
            onChange={(event) => setNote(event.target.value)}
            placeholder="e.g. Medical leave, library closed during exams"
          />
        </Field>
      </Modal>
    </div>
  );
}
