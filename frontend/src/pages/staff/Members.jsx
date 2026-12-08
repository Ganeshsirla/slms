import { useCallback, useEffect, useState } from 'react';
import { membersApi } from '../../api/index.js';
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
import { formatDate, titleCase } from '../../utils/format.js';

export default function Members() {
  const toast = useToast();
  const [data, setData] = useState(null);
  const [pending, setPending] = useState([]);
  const [filters, setFilters] = useState({ q: '', status: '' });
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [approving, setApproving] = useState(null);
  const [expiry, setExpiry] = useState('');
  const [editing, setEditing] = useState(null);
  const [editForm, setEditForm] = useState({ tier: 'UG', membershipExpiry: '', blocked: false });
  const [busy, setBusy] = useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [list, queue] = await Promise.all([
        membersApi.list({ q: filters.q || undefined, status: filters.status || undefined, page, size: 15 }),
        membersApi.pending(),
      ]);
      setData(list.data);
      setPending(queue.data);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setLoading(false);
    }
  }, [filters, page]);

  useEffect(() => {
    load();
  }, [load]);

  const openApprove = (member) => {
    setApproving(member);
    const date = new Date();
    date.setFullYear(date.getFullYear() + 1);
    setExpiry(date.toISOString().slice(0, 10));
  };

  const approve = async () => {
    if (!approving) return;
    setBusy(true);
    try {
      await membersApi.approve(approving.memberId, { membershipExpiry: expiry });
      toast.success(`${approving.name} approved and notified.`);
      setApproving(null);
      await load();
    } catch (err) {
      toast.error(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const openEdit = (member) => {
    setEditing(member);
    setEditForm({
      tier: member.tier,
      membershipExpiry: member.membershipExpiry || '',
      blocked: member.blocked,
    });
  };

  const saveEdit = async () => {
    if (!editing) return;
    setBusy(true);
    try {
      await membersApi.update(editing.memberId, {
        tier: editForm.tier,
        membershipExpiry: editForm.membershipExpiry || null,
        blocked: editForm.blocked,
      });
      toast.success('Membership updated.');
      setEditing(null);
      await load();
    } catch (err) {
      toast.error(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const toggleBlock = async (member) => {
    try {
      await membersApi.update(member.memberId, {
        tier: member.tier,
        membershipExpiry: member.membershipExpiry,
        blocked: !member.blocked,
      });
      toast.success(member.blocked ? 'Member unblocked.' : 'Member blocked.');
      await load();
    } catch (err) {
      toast.error(errorMessage(err));
    }
  };

  return (
    <div>
      <PageHeader
        eyebrow="Membership"
        title="Members & approvals"
        description="Self-registered students wait here until a librarian approves them. Blocking stops all borrowing."
      />

      {pending.length > 0 && (
        <section className="mb-8 rounded-2xl border border-amber-200 bg-amber-50 p-4">
          <h2 className="text-sm font-semibold uppercase tracking-wide text-amber-800">
            Awaiting approval ({pending.length})
          </h2>
          <ul className="mt-3 grid gap-2 sm:grid-cols-2">
            {pending.map((member) => (
              <li key={member.memberId} className="flex items-center justify-between rounded-xl bg-white px-3 py-2">
                <div>
                  <p className="text-sm font-semibold text-ink-800">{member.name}</p>
                  <p className="text-xs text-ink-500">
                    {member.rollNumber} · {member.department} · {member.tier}
                  </p>
                </div>
                <button type="button" className="btn-primary btn-sm" onClick={() => openApprove(member)}>
                  Approve
                </button>
              </li>
            ))}
          </ul>
        </section>
      )}

      <div className="card mb-6 flex flex-col gap-3 p-4 sm:flex-row sm:items-end">
        <div className="flex-1">
          <label className="label" htmlFor="member-search">
            Search
          </label>
          <input
            id="member-search"
            className="input"
            value={filters.q}
            onChange={(event) => {
              setFilters({ ...filters, q: event.target.value });
              setPage(0);
            }}
            placeholder="Name, email or roll number"
          />
        </div>
        <div className="sm:w-44">
          <label className="label" htmlFor="member-status">
            Account status
          </label>
          <select
            id="member-status"
            className="input"
            value={filters.status}
            onChange={(event) => {
              setFilters({ ...filters, status: event.target.value });
              setPage(0);
            }}
          >
            <option value="">All</option>
            <option value="ACTIVE">Active</option>
            <option value="PENDING">Pending</option>
            <option value="SUSPENDED">Suspended</option>
          </select>
        </div>
        <button type="button" className="btn-secondary" onClick={load}>
          Refresh
        </button>
      </div>

      {error && <ErrorState message={error} onRetry={load} />}

      {loading ? (
        <div className="space-y-3">
          {Array.from({ length: 6 }).map((_, index) => (
            <Skeleton key={index} className="h-16" />
          ))}
        </div>
      ) : !data?.content?.length ? (
        <EmptyState icon="◍" title="No members match" description="Try a different search or status." />
      ) : (
        <>
          <div className="overflow-x-auto rounded-2xl border border-ink-100 bg-white shadow-card scroll-thin">
            <table className="w-full min-w-[980px] border-collapse">
              <thead className="table-head">
                <tr>
                  <th className="px-4 py-3">Member</th>
                  <th className="px-4 py-3">Tier</th>
                  <th className="px-4 py-3">Expiry</th>
                  <th className="px-4 py-3">Loans</th>
                  <th className="px-4 py-3">Late</th>
                  <th className="px-4 py-3">Status</th>
                  <th className="px-4 py-3 text-right">Actions</th>
                </tr>
              </thead>
              <tbody>
                {data.content.map((member) => {
                  const expired = member.membershipExpiry && new Date(member.membershipExpiry) < new Date();
                  return (
                    <tr key={member.memberId}>
                      <td className="table-cell">
                        <p className="font-semibold text-ink-800">{member.name}</p>
                        <p className="text-xs text-ink-400">
                          {member.rollNumber} · {member.email}
                        </p>
                      </td>
                      <td className="table-cell">
                        <Badge tone="info">{member.tier}</Badge>
                      </td>
                      <td className="table-cell">
                        <p className={expired ? 'font-semibold text-rose-600' : ''}>{formatDate(member.membershipExpiry)}</p>
                        {expired && <span className="text-[11px] text-rose-500">expired</span>}
                      </td>
                      <td className="table-cell">{member.activeLoans}</td>
                      <td className="table-cell">{member.lateReturns}</td>
                      <td className="table-cell">
                        <div className="flex flex-wrap gap-1">
                          <Badge tone={member.accountStatus === 'ACTIVE' ? 'success' : 'warning'}>
                            {titleCase(member.accountStatus)}
                          </Badge>
                          {member.blocked && <Badge tone="danger">Blocked</Badge>}
                        </div>
                      </td>
                      <td className="table-cell">
                        <div className="flex justify-end gap-1.5">
                          <button type="button" className="btn-secondary btn-sm" onClick={() => openEdit(member)}>
                            Edit
                          </button>
                          <button type="button" className="btn-ghost btn-sm" onClick={() => toggleBlock(member)}>
                            {member.blocked ? 'Unblock' : 'Block'}
                          </button>
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
          <Pagination page={data.page} totalPages={data.totalPages} onChange={setPage} />
        </>
      )}

      <Modal
        open={Boolean(approving)}
        onClose={() => setApproving(null)}
        title="Approve membership"
        description={approving ? `${approving.name} · ${approving.rollNumber}` : ''}
        footer={
          <>
            <button type="button" className="btn-secondary" onClick={() => setApproving(null)}>
              Cancel
            </button>
            <button type="button" className="btn-primary" onClick={approve} disabled={busy}>
              {busy ? 'Approving…' : 'Approve & notify'}
            </button>
          </>
        }
      >
        <Field label="Membership valid until" htmlFor="approve-expiry">
          <input
            id="approve-expiry"
            type="date"
            className="input"
            value={expiry}
            onChange={(event) => setExpiry(event.target.value)}
          />
        </Field>
        <p className="mt-3 text-xs text-ink-500">
          The member receives an in-app notification and an email, and can sign in immediately.
        </p>
      </Modal>

      <Modal
        open={Boolean(editing)}
        onClose={() => setEditing(null)}
        title="Edit membership"
        description={editing ? `${editing.name} · ${editing.rollNumber}` : ''}
        footer={
          <>
            <button type="button" className="btn-secondary" onClick={() => setEditing(null)}>
              Cancel
            </button>
            <button type="button" className="btn-primary" onClick={saveEdit} disabled={busy}>
              {busy ? 'Saving…' : 'Save'}
            </button>
          </>
        }
      >
        <div className="space-y-4">
          <Field label="Tier" htmlFor="edit-tier" hint="Tier controls loan limit and loan period.">
            <select
              id="edit-tier"
              className="input"
              value={editForm.tier}
              onChange={(event) => setEditForm({ ...editForm, tier: event.target.value })}
            >
              <option value="UG">UG</option>
              <option value="PG">PG</option>
              <option value="FACULTY">Faculty</option>
            </select>
          </Field>
          <Field label="Membership expiry" htmlFor="edit-expiry">
            <input
              id="edit-expiry"
              type="date"
              className="input"
              value={editForm.membershipExpiry || ''}
              onChange={(event) => setEditForm({ ...editForm, membershipExpiry: event.target.value })}
            />
          </Field>
          <label className="flex items-center gap-2 text-sm font-medium text-ink-700">
            <input
              type="checkbox"
              className="h-4 w-4 rounded border-ink-300 text-brand-700"
              checked={editForm.blocked}
              onChange={(event) => setEditForm({ ...editForm, blocked: event.target.checked })}
            />
            Block this member from borrowing
          </label>
        </div>
      </Modal>
    </div>
  );
}
