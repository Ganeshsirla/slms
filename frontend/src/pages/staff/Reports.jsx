import { useState } from 'react';
import { adminApi } from '../../api/index.js';
import { errorMessage } from '../../api/client.js';
import { useToast } from '../../components/Toast.jsx';
import { Badge, PageHeader, Skeleton } from '../../components/ui.jsx';
import { titleCase, toneFor } from '../../utils/format.js';

const REPORTS = [
  { type: 'overdue', title: 'Overdue loans', description: 'Every open loan past its due date, with days late, accruing fine and risk band.' },
  { type: 'inventory', title: 'Inventory', description: 'All physical copies with accession, shelf, condition and status.' },
  { type: 'members', title: 'Members', description: 'Membership tiers, expiry, late returns and unpaid fines.' },
  { type: 'fines', title: 'Fines ledger', description: 'Every fine raised, its status and any waiver note.' },
];

export default function Reports() {
  const toast = useToast();
  const [busy, setBusy] = useState(null);
  const [month, setMonth] = useState(new Date().toISOString().slice(0, 7));
  const [acquisitions, setAcquisitions] = useState(null);

  const download = async (type, withMonth = false) => {
    setBusy(type);
    try {
      await adminApi.downloadCsv(type, withMonth ? month : undefined);
      toast.success(`${titleCase(type)} report downloaded.`);
    } catch (err) {
      toast.error(errorMessage(err));
    } finally {
      setBusy(null);
    }
  };

  const loadAcquisitions = async () => {
    setBusy('acquisitions');
    try {
      const { data } = await adminApi.acquisitions();
      setAcquisitions(data);
      toast.info('Forecast refreshed.');
    } catch (err) {
      toast.error(errorMessage(err));
    } finally {
      setBusy(null);
    }
  };

  return (
    <div>
      <PageHeader
        eyebrow="Reporting"
        title="Reports & exports"
        description="CSV exports open in Excel or Sheets. Every figure is computed from live circulation data."
      />

      <div className="grid gap-4 sm:grid-cols-2">
        {REPORTS.map((report) => (
          <div key={report.type} className="card flex flex-col p-5">
            <h2 className="text-lg font-semibold text-ink-900">{report.title}</h2>
            <p className="mt-1 flex-1 text-sm text-ink-500">{report.description}</p>
            <button
              type="button"
              className="btn-secondary mt-4 self-start"
              onClick={() => download(report.type)}
              disabled={busy === report.type}
            >
              {busy === report.type ? 'Preparing…' : 'Download CSV'}
            </button>
          </div>
        ))}
      </div>

      <div className="card mt-6 p-5">
        <h2 className="text-lg font-semibold text-ink-900">Monthly circulation report</h2>
        <p className="mt-1 text-sm text-ink-500">
          Loans issued, returned, still open, fines raised and a per-category breakdown for one month.
        </p>
        <div className="mt-4 flex flex-col gap-3 sm:flex-row sm:items-end">
          <div className="sm:w-52">
            <label className="label" htmlFor="report-month">
              Month
            </label>
            <input
              id="report-month"
              type="month"
              className="input"
              value={month}
              onChange={(event) => setMonth(event.target.value)}
            />
          </div>
          <button
            type="button"
            className="btn-primary"
            onClick={() => download('circulation', true)}
            disabled={busy === 'circulation'}
          >
            {busy === 'circulation' ? 'Preparing…' : 'Download circulation CSV'}
          </button>
        </div>
      </div>

      <div className="card mt-6 p-5">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <h2 className="text-lg font-semibold text-ink-900">Acquisition forecast</h2>
            <p className="text-sm text-ink-500">
              12-month counts, 3-month moving average and least-squares trend per category.
            </p>
          </div>
          <button type="button" className="btn-secondary btn-sm" onClick={loadAcquisitions}>
            {busy === 'acquisitions' ? 'Loading…' : acquisitions ? 'Refresh' : 'Show numbers'}
          </button>
        </div>

        {acquisitions === null ? (
          <p className="mt-4 text-sm text-ink-500">
            Run the forecast to see the numbers behind each “buy more” or “review” recommendation.
          </p>
        ) : (
          <div className="mt-4 overflow-x-auto scroll-thin">
            <table className="w-full min-w-[720px] border-collapse">
              <thead className="table-head">
                <tr>
                  <th className="px-4 py-3">Category</th>
                  <th className="px-4 py-3">3-month average</th>
                  <th className="px-4 py-3">Trend / month</th>
                  <th className="px-4 py-3">Growth</th>
                  <th className="px-4 py-3">Advice</th>
                </tr>
              </thead>
              <tbody>
                {acquisitions.categories.map((category) => (
                  <tr key={category.category}>
                    <td className="table-cell font-medium text-ink-800">{category.category}</td>
                    <td className="table-cell">{category.movingAverage3.toFixed(1)}</td>
                    <td className="table-cell">{category.slope > 0 ? '+' : ''}{category.slope.toFixed(2)}</td>
                    <td className="table-cell">{category.growthPercent > 0 ? '+' : ''}{category.growthPercent.toFixed(0)}%</td>
                    <td className="table-cell">
                      <Badge tone={toneFor(category.action)}>{titleCase(category.action)}</Badge>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      <p className="mt-6 text-xs text-ink-400">
        PDF export is not included; CSV keeps the report pipeline dependency-free and easy to verify. This is listed as
        a known limitation in the README.
      </p>

      {busy === 'acquisitions' && <Skeleton className="mt-4 h-24" />}
    </div>
  );
}
