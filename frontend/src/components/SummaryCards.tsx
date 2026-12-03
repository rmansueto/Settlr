import type { ReconciliationSummary } from '../types/reconciliation';
import { formatPhp } from '../utils/format';

interface SummaryCardsProps {
  summary: ReconciliationSummary;
}

export function SummaryCards({ summary }: SummaryCardsProps) {
  return (
    <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
      <div className="rounded-xl border border-slate-200 bg-white p-4 shadow-sm">
        <p className="text-xs font-medium uppercase tracking-wide text-slate-500">
          Payments / Orders
        </p>
        <p className="mt-2 text-2xl font-bold text-slate-900">
          {summary.paymentCount} <span className="text-base font-normal text-slate-400">/</span>{' '}
          {summary.orderCount}
        </p>
        <p className="mt-1 text-xs text-slate-500">Uploaded rows</p>
      </div>

      <div className="rounded-xl border border-emerald-200 bg-emerald-50/40 p-4 shadow-sm">
        <p className="text-xs font-medium uppercase tracking-wide text-emerald-700">Matched</p>
        <p className="mt-2 text-2xl font-bold text-emerald-900">{summary.matchedCount}</p>
        <p className="mt-1 text-xs text-emerald-700">
          {formatPhp(summary.matchedTotalCentavos)} matched
        </p>
      </div>

      <div className="rounded-xl border border-amber-200 bg-amber-50/40 p-4 shadow-sm">
        <p className="text-xs font-medium uppercase tracking-wide text-amber-800">
          Needs Attention
        </p>
        <p className="mt-2 text-2xl font-bold text-amber-900">{summary.unresolvedExceptionCount}</p>
        <p className="mt-1 text-xs text-amber-800">{summary.resolvedCount} resolved</p>
      </div>

      <div className="rounded-xl border border-slate-200 bg-white p-4 shadow-sm">
        <p className="text-xs font-medium uppercase tracking-wide text-slate-500">
          Expected vs. Received
        </p>
        <p className="mt-2 text-lg font-bold text-slate-900">
          {formatPhp(summary.expectedTotalCentavos)}
        </p>
        <p className="mt-1 text-xs text-slate-600">
          Received: <strong>{formatPhp(summary.receivedTotalCentavos)}</strong> (variance{' '}
          <span
            className={
              summary.varianceCentavos === 0
                ? 'text-emerald-700'
                : summary.varianceCentavos < 0
                  ? 'text-rose-700'
                  : 'text-amber-700'
            }
          >
            {summary.varianceCentavos >= 0 ? '+' : ''}
            {formatPhp(summary.varianceCentavos)}
          </span>
          )
        </p>
      </div>
    </div>
  );
}
