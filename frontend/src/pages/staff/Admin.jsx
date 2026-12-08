import { useCallback, useEffect, useState } from 'react';
import { adminApi } from '../../api/index.js';
import { errorMessage } from '../../api/client.js';
import { useToast } from '../../components/Toast.jsx';
import { useAuth } from '../../auth/AuthContext.jsx';
import { Badge, EmptyState, ErrorState, PageHeader, Skeleton } from '../../components/ui.jsx';
import { formatDateTime, titleCase } from '../../utils/format.js';

const TABS = [
  { id: 'settings', label: 'System settings' },
  { id: 'users', label: 'Users & roles' },
  { id: 'audit', label: 'Audit log' },
];

export default function Admin() {
  const toast = useToast();
  const { user } = useAuth();
  const [tab, setTab] = useState('settings');
  const [settings, setSettings] = useState([]);
  const [users, setUsers] = useState(null);
  const [audit, setAudit] = useState(null);
  const [edits, setEdits] = useState({});
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [settingsResponse, usersResponse, auditResponse] = await Promise.all([
        adminApi.settings(),
        adminApi.users({ size: 20 }),
        adminApi.audit({ size: 25 }),
      ]);
      setSettings(settingsResponse.data);
      setUsers(usersResponse.data);
      setAudit(auditResponse.data);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  const saveSetting = async (key) => {
    const value = edits[key];
    if (value === undefined) return;
    try {
      const { data } = await adminApi.updateSetting(key, value);
      toast.success(`${key} updated to "${data.value}".`);
      setEdits((current) => {
        const next = { ...current };
        delete next[key];
        return next;
      });
      await load();
    } catch (err) {
      toast.error(errorMessage(err));
    }
  };

  const changeRole = async (target, role) => {
    try {
      await adminApi.updateRole(target.id, role);
      toast.success(`${target.name} is now ${titleCase(role)}.`);
      await load();
    } catch (err) {
      toast.error(errorMessage(err));
    }
  };

  return (
    <div>
      <PageHeader
        eyebrow="Administration"
        title="System control"
        description="Loan limits and fine rates are data, not code. Role changes and every state change are audited."
      />

      <div className="mb-6 flex flex-wrap gap-2">
        {TABS.map((item) => (
          <button
            key={item.id}
            type="button"
            onClick={() => setTab(item.id)}
            className={tab === item.id ? 'btn-primary btn-sm' : 'btn-secondary btn-sm'}
          >
            {item.label}
          </button>
        ))}
      </div>

      {error && <ErrorState message={error} onRetry={load} />}

      {loading ? (
        <div className="space-y-3">
          {Array.from({ length: 8 }).map((_, index) => (
            <Skeleton key={index} className="h-12" />
          ))}
        </div>
      ) : (
        <>
          {tab === 'settings' && (
            <div className="overflow-x-auto rounded-2xl border border-ink-100 bg-white shadow-card scroll-thin">
              <table className="w-full min-w-[780px] border-collapse">
                <thead className="table-head">
                  <tr>
                    <th className="px-4 py-3">Key</th>
                    <th className="px-4 py-3">Description</th>
                    <th className="px-4 py-3">Value</th>
                    <th className="px-4 py-3 text-right">Save</th>
                  </tr>
                </thead>
                <tbody>
                  {settings.map((setting) => (
                    <tr key={setting.key}>
                      <td className="table-cell font-mono text-xs font-semibold text-ink-800">{setting.key}</td>
                      <td className="table-cell text-xs text-ink-500">{setting.description}</td>
                      <td className="table-cell">
                        <input
                          className="input max-w-[160px] py-1.5 text-xs"
                          value={edits[setting.key] ?? setting.value}
                          onChange={(event) => setEdits({ ...edits, [setting.key]: event.target.value })}
                          aria-label={`Value for ${setting.key}`}
                        />
                      </td>
                      <td className="table-cell text-right">
                        <button
                          type="button"
                          className="btn-secondary btn-sm"
                          disabled={edits[setting.key] === undefined}
                          onClick={() => saveSetting(setting.key)}
                        >
                          Save
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}

          {tab === 'users' && (
            <>
              {!users?.content?.length ? (
                <EmptyState title="No users" description="User accounts appear here." />
              ) : (
                <div className="overflow-x-auto rounded-2xl border border-ink-100 bg-white shadow-card scroll-thin">
                  <table className="w-full min-w-[760px] border-collapse">
                    <thead className="table-head">
                      <tr>
                        <th className="px-4 py-3">User</th>
                        <th className="px-4 py-3">Status</th>
                        <th className="px-4 py-3">Joined</th>
                        <th className="px-4 py-3 text-right">Role</th>
                      </tr>
                    </thead>
                    <tbody>
                      {users.content.map((account) => (
                        <tr key={account.id}>
                          <td className="table-cell">
                            <p className="font-semibold text-ink-800">{account.name}</p>
                            <p className="text-xs text-ink-400">{account.email}</p>
                          </td>
                          <td className="table-cell">
                            <Badge tone={account.status === 'ACTIVE' ? 'success' : 'warning'}>
                              {titleCase(account.status)}
                            </Badge>
                          </td>
                          <td className="table-cell">{formatDateTime(account.createdAt)}</td>
                          <td className="table-cell">
                            <div className="flex justify-end">
                              <select
                                className="input max-w-[150px] py-1.5 text-xs"
                                value={account.role}
                                disabled={account.id === user?.id}
                                onChange={(event) => changeRole(account, event.target.value)}
                                aria-label={`Role for ${account.name}`}
                              >
                                <option value="STUDENT">Student</option>
                                <option value="LIBRARIAN">Librarian</option>
                                <option value="ADMIN">Admin</option>
                              </select>
                            </div>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
              <p className="mt-3 text-xs text-ink-400">You cannot change your own role — a safeguard against lockout.</p>
            </>
          )}

          {tab === 'audit' && (
            <>
              {!audit?.content?.length ? (
                <EmptyState title="No audit entries" description="State-changing actions are recorded here." />
              ) : (
                <ul className="space-y-2">
                  {audit.content.map((entry) => (
                    <li key={entry.id} className="card p-4">
                      <div className="flex flex-wrap items-center gap-2">
                        <Badge tone="info">{entry.action}</Badge>
                        <span className="text-sm font-medium text-ink-800">{entry.entity}</span>
                        <span className="font-mono text-xs text-ink-400">#{entry.entityId || '—'}</span>
                        <span className="ml-auto text-xs text-ink-400">{formatDateTime(entry.at)}</span>
                      </div>
                      <p className="mt-1 text-xs text-ink-500">
                        Actor: {entry.actorName}
                        {entry.beforeJson && <span className="ml-2 font-mono text-[11px] text-ink-400">before {entry.beforeJson}</span>}
                        {entry.afterJson && <span className="ml-2 font-mono text-[11px] text-ink-400">after {entry.afterJson}</span>}
                      </p>
                    </li>
                  ))}
                </ul>
              )}
            </>
          )}
        </>
      )}
    </div>
  );
}
