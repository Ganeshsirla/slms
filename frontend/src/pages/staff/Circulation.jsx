import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { adminApi, booksApi, loansApi, membersApi, qrUrl } from '../../api/index.js';
import { errorMessage } from '../../api/client.js';
import { useToast } from '../../components/Toast.jsx';
import Icon from '../../components/Icon.jsx';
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
import { dueInfo, formatDate, money, titleCase, toneFor } from '../../utils/format.js';

export default function Circulation() {
  const toast = useToast();
  const [filters, setFilters] = useState({ status: '', overdueOnly: false });
  const [page, setPage] = useState(0);
  const [loans, setLoans] = useState(null);
  const [risk, setRisk] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [issueOpen, setIssueOpen] = useState(false);
  const [memberQuery, setMemberQuery] = useState('');
  const [memberResults, setMemberResults] = useState([]);
  const [member, setMember] = useState(null);
  const [bookQuery, setBookQuery] = useState('');
  const [bookResults, setBookResults] = useState([]);
  const [book, setBook] = useState(null);
  const [copies, setCopies] = useState([]);
  const [copyId, setCopyId] = useState('');
  const [accession, setAccession] = useState('');
  const [issuing, setIssuing] = useState(false);

  const [returning, setReturning] = useState(null);
  const [condition, setCondition] = useState('GOOD');
  const [busy, setBusy] = useState(false);
  const [nudge, setNudge] = useState(null);
  const [nudgeMessage, setNudgeMessage] = useState('');

  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [list, riskList] = await Promise.all([
        loansApi.list({
          page,
          size: 15,
          status: filters.status || undefined,
          overdueOnly: filters.overdueOnly || undefined,
        }),
        loansApi.atRisk(10),
      ]);
      setLoans(list.data);
      setRisk(riskList.data);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setLoading(false);
    }
  }, [page, filters]);

  useEffect(() => {
    load();
  }, [load]);

  useEffect(() => {
    if (!issueOpen) return undefined;
    const timer = window.setTimeout(() => {
      membersApi
        .list({ q: memberQuery || undefined, size: 6 })
        .then(({ data }) => setMemberResults(data.content))
        .catch(() => setMemberResults([]));
    }, 300);
    return () => window.clearTimeout(timer);
  }, [memberQuery, issueOpen]);

  useEffect(() => {
    if (!issueOpen) return undefined;
    const timer = window.setTimeout(() => {
      booksApi
        .list({ q: bookQuery || undefined, size: 6 })
        .then(({ data }) => setBookResults(data.hits.map((hit) => hit.book)))
        .catch(() => setBookResults([]));
    }, 300);
    return () => window.clearTimeout(timer);
  }, [bookQuery, issueOpen]);

  const chooseBook = async (selected) => {
    setBook(selected);
    setBookResults([]);
    try {
      const { data } = await booksApi.copies(selected.id);
      const available = data.filter((copy) => copy.status === 'AVAILABLE');
      setCopies(available);
      setCopyId(available[0]?.id ?? '');
    } catch (err) {
      toast.error(errorMessage(err));
      setCopies([]);
    }
  };

  const resetIssue = () => {
    setMember(null);
    setBook(null);
    setCopies([]);
    setCopyId('');
    setAccession('');
    setMemberQuery('');
    setBookQuery('');
    setMemberResults([]);
    setBookResults([]);
  };

  const submitIssue = async (event) => {
    event.preventDefault();
    if (!member) {
      toast.error('Choose a member first.');
      return;
    }
    setIssuing(true);
    try {
      const { data } = await loansApi.issue({
        memberId: member.memberId,
        copyId: accession ? undefined : Number(copyId),
        accessionNo: accession ? accession.replace(/^SLMS:COPY:/i, '').trim() : undefined,
      });
      toast.success(`Issued "${data.bookTitle}" — due ${formatDate(data.dueAt)}.`);
      setIssueOpen(false);
      resetIssue();
      await load();
    } catch (err) {
      toast.error(errorMessage(err));
    } finally {
      setIssuing(false);
    }
  };

  const submitReturn = async () => {
    if (!returning) return;
    setBusy(true);
    try {
      const { data } = await loansApi.returnLoan(returning.id, { condition });
      toast.success(data.message);
      setReturning(null);
      setCondition('GOOD');
      await load();
    } catch (err) {
      toast.error(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const renew = async (loan) => {
    try {
      await loansApi.renew(loan.id);
      toast.success('Loan renewed.');
      await load();
    } catch (err) {
      toast.error(errorMessage(err));
    }
  };

  const openNudge = (loan) => {
    setNudge(loan);
    setNudgeMessage(`Reminder: "${loan.bookTitle}" was due on ${formatDate(loan.dueAt)}. Please return or renew it.`);
  };

  const sendNudge = async () => {
    if (!nudge) return;
    setBusy(true);
    try {
      const { data } = await adminApi.nudge(nudge.id, nudgeMessage);
      toast.success(data.message);
      setNudge(null);
    } catch (err) {
      toast.error(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  return (
    <div>
      <PageHeader
        eyebrow="Circulation desk"
        title="Issue, return and renew"
        description="Every rule is checked on the server: membership, loan limit, fine cap, copy state and holds."
        actions={
          <button type="button" className="btn-primary" onClick={() => setIssueOpen(true)}>
            <Icon name="scan" className="h-4 w-4" /> Issue a copy
          </button>
        }
      />

      <div className="card mb-6 flex flex-col gap-3 p-4 sm:flex-row sm:items-end">
        <div className="sm:w-52">
          <label className="label" htmlFor="loan-status">
            Status
          </label>
          <select
            id="loan-status"
            className="input"
            value={filters.status}
            onChange={(event) => {
              setFilters({ ...filters, status: event.target.value });
              setPage(0);
            }}
          >
            <option value="">All loans</option>
            <option value="ACTIVE">Active</option>
            <option value="OVERDUE">Overdue</option>
            <option value="RETURNED">Returned</option>
          </select>
        </div>
        <label className="flex items-center gap-2 pb-2.5 text-sm font-medium text-ink-700">
          <input
            type="checkbox"
            className="h-4 w-4 rounded border-ink-300 text-brand-700"
            checked={filters.overdueOnly}
            onChange={(event) => {
              setFilters({ ...filters, overdueOnly: event.target.checked });
              setPage(0);
            }}
          />
          Overdue only
        </label>
        <div className="ml-auto flex gap-2">
          <Link to="/staff" className="btn-secondary btn-sm">
            Dashboard
          </Link>
          <button type="button" className="btn-secondary btn-sm" onClick={load}>
            Refresh
          </button>
        </div>
      </div>

      {error && <ErrorState message={error} onRetry={load} />}

      {loading ? (
        <div className="space-y-3">
          {Array.from({ length: 6 }).map((_, index) => (
            <Skeleton key={index} className="h-14" />
          ))}
        </div>
      ) : !loans?.content?.length ? (
        <EmptyState icon="▤" title="No loans match these filters" description="Try a different status or issue a book." />
      ) : (
        <>
          <div className="overflow-x-auto rounded-2xl border border-ink-100 bg-white shadow-card scroll-thin">
            <table className="w-full min-w-[980px] border-collapse">
              <thead className="table-head">
                <tr>
                  <th className="px-4 py-3">Book / copy</th>
                  <th className="px-4 py-3">Member</th>
                  <th className="px-4 py-3">Issued</th>
                  <th className="px-4 py-3">Due</th>
                  <th className="px-4 py-3">Risk</th>
                  <th className="px-4 py-3">Status</th>
                  <th className="px-4 py-3 text-right">Actions</th>
                </tr>
              </thead>
              <tbody>
                {loans.content.map((loan) => {
                  const due = dueInfo(loan.dueAt);
                  const open = loan.status !== 'RETURNED';
                  return (
                    <tr key={loan.id}>
                      <td className="table-cell">
                        <p className="max-w-[260px] truncate font-semibold text-ink-800">{loan.bookTitle}</p>
                        <p className="font-mono text-[11px] text-ink-400">{loan.accessionNo}</p>
                      </td>
                      <td className="table-cell">
                        <p className="font-medium text-ink-800">{loan.memberName}</p>
                        <p className="text-xs text-ink-400">{loan.rollNumber}</p>
                      </td>
                      <td className="table-cell">{formatDate(loan.issuedAt)}</td>
                      <td className="table-cell">
                        <p>{formatDate(loan.dueAt)}</p>
                        {open ? <Badge tone={due.tone}>{due.label}</Badge> : <span className="text-xs text-ink-400">closed</span>}
                      </td>
                      <td className="table-cell">
                        {loan.riskBand ? (
                          <Badge tone={toneFor(loan.riskBand)}>{titleCase(loan.riskBand)}</Badge>
                        ) : (
                          <span className="text-xs text-ink-400">—</span>
                        )}
                      </td>
                      <td className="table-cell">
                        <Badge tone={toneFor(loan.status)}>{titleCase(loan.status)}</Badge>
                        {loan.renewCount > 0 && <p className="mt-1 text-[11px] text-ink-400">{loan.renewCount} renewal(s)</p>}
                      </td>
                      <td className="table-cell">
                        <div className="flex justify-end gap-1.5">
                          {open ? (
                            <>
                              <button
                                type="button"
                                className="btn-primary btn-sm"
                                onClick={() => {
                                  setReturning(loan);
                                  setCondition('GOOD');
                                }}
                              >
                                Return
                              </button>
                              <button
                                type="button"
                                className="btn-secondary btn-sm"
                                disabled={!loan.renewable}
                                onClick={() => renew(loan)}
                              >
                                Renew
                              </button>
                              <button type="button" className="btn-ghost btn-sm" onClick={() => openNudge(loan)}>
                                Nudge
                              </button>
                            </>
                          ) : (
                            <span className="text-xs text-ink-400">Fine {money(loan.accruingFine)}</span>
                          )}
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
          <Pagination page={loans.page} totalPages={loans.totalPages} onChange={setPage} />
        </>
      )}

      <section className="mt-10">
        <h2 className="mb-3 text-xl font-semibold text-ink-900">Risk watchlist</h2>
        {risk.length === 0 ? (
          <div className="card p-5 text-sm text-ink-500">No open loans to score.</div>
        ) : (
          <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
            {risk.map((loan) => (
              <div key={loan.id} className="card p-4">
                <div className="flex items-center justify-between">
                  <Badge tone={toneFor(loan.riskBand)}>
                    {titleCase(loan.riskBand)} · {Math.round((loan.riskScore || 0) * 100)}%
                  </Badge>
                  <span className="text-[11px] text-ink-400">{loan.rollNumber}</span>
                </div>
                <p className="mt-2 line-clamp-2 text-sm font-semibold text-ink-800">{loan.bookTitle}</p>
                <p className="text-xs text-ink-500">Due {formatDate(loan.dueAt)}</p>
                <button type="button" className="btn-secondary btn-sm mt-3 w-full" onClick={() => openNudge(loan)}>
                  Send nudge
                </button>
              </div>
            ))}
          </div>
        )}
      </section>

      <Modal
        open={issueOpen}
        onClose={() => {
          setIssueOpen(false);
          resetIssue();
        }}
        title="Issue a copy"
        description="Pick a member, then a title and copy — or scan the copy QR / type its accession number."
        wide
        footer={
          <>
            <button type="button" className="btn-secondary" onClick={() => setIssueOpen(false)}>
              Cancel
            </button>
            <button type="submit" form="issue-form" className="btn-primary" disabled={issuing}>
              {issuing ? 'Issuing…' : 'Issue book'}
            </button>
          </>
        }
      >
        <form id="issue-form" onSubmit={submitIssue} className="space-y-4">
          <div>
            <p className="label">1. Member</p>
            {member ? (
              <div className="flex items-center justify-between rounded-xl border border-brand-200 bg-brand-50 px-3 py-2.5">
                <div>
                  <p className="text-sm font-semibold text-brand-900">{member.name}</p>
                  <p className="text-xs text-brand-700">
                    {member.rollNumber} · {member.tier} · {member.activeLoans} active loan(s)
                  </p>
                </div>
                <button type="button" className="btn-ghost btn-sm" onClick={() => setMember(null)}>
                  Change
                </button>
              </div>
            ) : (
              <>
                <input
                  className="input"
                  value={memberQuery}
                  onChange={(event) => setMemberQuery(event.target.value)}
                  placeholder="Search by name, email or roll number"
                />
                {memberResults.length > 0 && (
                  <ul className="mt-2 max-h-40 overflow-y-auto rounded-xl border border-ink-100">
                    {memberResults.map((item) => (
                      <li key={item.memberId}>
                        <button
                          type="button"
                          className="flex w-full items-center justify-between px-3 py-2 text-left text-sm hover:bg-brand-50"
                          onClick={() => {
                            setMember(item);
                            setMemberResults([]);
                          }}
                        >
                          <span>
                            <span className="font-medium text-ink-800">{item.name}</span>
                            <span className="ml-2 text-xs text-ink-400">{item.rollNumber}</span>
                          </span>
                          <Badge tone={item.accountStatus === 'ACTIVE' ? 'success' : 'warning'}>
                            {titleCase(item.accountStatus)}
                          </Badge>
                        </button>
                      </li>
                    ))}
                  </ul>
                )}
              </>
            )}
          </div>

          <div>
            <p className="label">2. Title</p>
            {book ? (
              <div className="flex items-center justify-between rounded-xl border border-brand-200 bg-brand-50 px-3 py-2.5">
                <div>
                  <p className="text-sm font-semibold text-brand-900">{book.title}</p>
                  <p className="text-xs text-brand-700">
                    {book.authors} · {copies.length} copy(ies) available
                  </p>
                </div>
                <button
                  type="button"
                  className="btn-ghost btn-sm"
                  onClick={() => {
                    setBook(null);
                    setCopies([]);
                  }}
                >
                  Change
                </button>
              </div>
            ) : (
              <>
                <input
                  className="input"
                  value={bookQuery}
                  onChange={(event) => setBookQuery(event.target.value)}
                  placeholder="Search the catalogue"
                />
                {bookResults.length > 0 && (
                  <ul className="mt-2 max-h-40 overflow-y-auto rounded-xl border border-ink-100">
                    {bookResults.map((item) => (
                      <li key={item.id}>
                        <button
                          type="button"
                          className="flex w-full items-center justify-between px-3 py-2 text-left text-sm hover:bg-brand-50"
                          onClick={() => chooseBook(item)}
                        >
                          <span className="pr-2">
                            <span className="font-medium text-ink-800">{item.title}</span>
                            <span className="ml-2 text-xs text-ink-400">{item.authors}</span>
                          </span>
                          <Badge tone={item.availableCopies > 0 ? 'success' : 'warning'}>
                            {item.availableCopies} free
                          </Badge>
                        </button>
                      </li>
                    ))}
                  </ul>
                )}
              </>
            )}
          </div>

          <div className="grid gap-4 sm:grid-cols-2">
            <Field label="3. Copy" htmlFor="issue-copy" hint={copies.length === 0 && book ? 'No copies available — take a reservation instead.' : undefined}>
              <select
                id="issue-copy"
                className="input"
                value={copyId}
                disabled={!copies.length || Boolean(accession)}
                onChange={(event) => setCopyId(event.target.value)}
              >
                <option value="">Select a copy</option>
                {copies.map((copy) => (
                  <option key={copy.id} value={copy.id}>
                    {copy.accessionNo} · {copy.shelf || 'no shelf'}
                  </option>
                ))}
              </select>
            </Field>
            <Field label="Or scan accession / QR" htmlFor="issue-accession">
              <input
                id="issue-accession"
                className="input font-mono text-xs"
                value={accession}
                onChange={(event) => setAccession(event.target.value)}
                placeholder="SLMS:COPY:SLMS-1001"
              />
            </Field>
          </div>

          {book && copies.length > 0 && (
            <div className="flex items-center gap-3 rounded-xl bg-ink-50 p-3">
              <img
                src={qrUrl('copy', copies[0].accessionNo, 88)}
                alt={`QR for ${copies[0].accessionNo}`}
                className="h-16 w-16 rounded bg-white p-1"
              />
              <p className="text-xs text-ink-600">
                QR encodes <span className="font-mono">{`SLMS:COPY:${copies[0].accessionNo}`}</span>. Scanning at the
                desk fills the accession field.
              </p>
            </div>
          )}
        </form>
      </Modal>

      <Modal
        open={Boolean(returning)}
        onClose={() => setReturning(null)}
        title="Process return"
        description={returning ? `${returning.bookTitle} · ${returning.memberName}` : ''}
        footer={
          <>
            <button type="button" className="btn-secondary" onClick={() => setReturning(null)}>
              Cancel
            </button>
            <button type="button" className="btn-primary" onClick={submitReturn} disabled={busy}>
              {busy ? 'Processing…' : 'Confirm return'}
            </button>
          </>
        }
      >
        <Field label="Copy condition on return" htmlFor="return-condition">
          <select
            id="return-condition"
            className="input"
            value={condition}
            onChange={(event) => setCondition(event.target.value)}
          >
            <option value="GOOD">Good — back on the shelf</option>
            <option value="FAIR">Fair — back on the shelf</option>
            <option value="DAMAGED">Damaged — do not reissue</option>
            <option value="LOST">Lost — do not reissue</option>
          </select>
        </Field>
        <p className="mt-3 text-xs text-ink-500">
          Overdue days are counted from the due date; the grace period and per-day rate come from system settings. If
          somebody is waiting, the copy is held for them automatically.
        </p>
      </Modal>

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
              {busy ? 'Sending…' : 'Send'}
            </button>
          </>
        }
      >
        <Field label="Message" htmlFor="circ-nudge">
          <textarea
            id="circ-nudge"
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
