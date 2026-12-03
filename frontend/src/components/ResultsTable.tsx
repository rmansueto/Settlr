import type { MatchResultItem } from '../types/reconciliation';
import { formatPhp, formatTimestamp } from '../utils/format';
import { StatusBadge } from './StatusBadge';

interface ResultsTableProps {
  items: MatchResultItem[];
  loading: boolean;
  onResolveClick: (item: MatchResultItem) => void;
}

export function ResultsTable({ items, loading, onResolveClick }: ResultsTableProps) {
  if (loading) {
    return (
      <div className="rounded-xl border border-slate-200 bg-white p-8 text-center text-sm text-slate-500">
        Loading reconciliation results...
      </div>
    );
  }

  if (items.length === 0) {
    return (
      <div className="rounded-xl border border-slate-200 bg-white p-8 text-center text-sm text-slate-500">
        No results match the selected filter.
      </div>
    );
  }

  return (
    <div className="overflow-x-auto rounded-xl border border-slate-200 bg-white shadow-sm">
      <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
        <thead className="bg-slate-50 text-xs uppercase tracking-wide text-slate-600">
          <tr>
            <th className="px-4 py-3 font-semibold">Status</th>
            <th className="px-4 py-3 font-semibold">Order</th>
            <th className="px-4 py-3 font-semibold">Payment</th>
            <th className="px-4 py-3 font-semibold">Reason</th>
            <th className="px-4 py-3 font-semibold">Resolution</th>
            <th className="px-4 py-3 text-right font-semibold">Action</th>
          </tr>
        </thead>
        <tbody className="divide-y divide-slate-100">
          {items.map((item) => (
            <tr key={item.id} className="align-top hover:bg-slate-50/70">
              <td className="px-4 py-3">
                <div className="flex flex-col gap-1">
                  <StatusBadge status={item.status} />
                  <span className="text-xs text-slate-500">
                    {Math.round(item.confidence * 100)}% conf
                  </span>
                </div>
              </td>

              <td className="max-w-[220px] px-4 py-3">
                {item.order ? (
                  <div className="space-y-0.5 break-words">
                    <div className="font-medium text-slate-900">
                      {item.order.orderId} · {formatPhp(item.order.amountCentavos)}
                    </div>
                    <div className="text-xs text-slate-600">
                      {item.order.buyerName ?? 'No buyer name'}
                    </div>
                    <div className="text-xs text-slate-500">
                      {formatTimestamp(item.order.orderDate)}
                      {item.order.expectedReference
                        ? ` · Ref: ${item.order.expectedReference}`
                        : ''}
                    </div>
                  </div>
                ) : (
                  <span className="text-xs italic text-slate-400">No linked order</span>
                )}
              </td>

              <td className="max-w-[220px] px-4 py-3">
                {item.payment ? (
                  <div className="space-y-0.5 break-words">
                    <div className="font-medium text-slate-900">
                      {formatPhp(item.payment.amountCentavos)}
                      {item.payment.channel ? ` · ${item.payment.channel}` : ''}
                    </div>
                    <div className="text-xs text-slate-600">
                      {item.payment.senderName ?? 'No sender name'}
                    </div>
                    <div className="text-xs text-slate-500">
                      {formatTimestamp(item.payment.paymentDate)}
                      {item.payment.reference ? ` · Ref: ${item.payment.reference}` : ''}
                    </div>
                  </div>
                ) : (
                  <span className="text-xs italic text-slate-400">No linked payment</span>
                )}
              </td>

              <td className="max-w-[260px] px-4 py-3 text-xs text-slate-700 break-words">
                {item.reason}
              </td>

              <td className="max-w-[200px] px-4 py-3 text-xs break-words">
                {item.resolved ? (
                  <div className="space-y-0.5">
                    <span className="inline-flex rounded bg-emerald-100 px-2 py-0.5 font-medium text-emerald-800">
                      Resolved
                    </span>
                    {item.resolutionNote && <p className="text-slate-600">{item.resolutionNote}</p>}
                  </div>
                ) : (
                  <span className="text-slate-400">Open</span>
                )}
              </td>

              <td className="px-4 py-3 text-right">
                <button
                  type="button"
                  onClick={() => onResolveClick(item)}
                  className="rounded-md border border-slate-300 bg-white px-2.5 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50"
                >
                  {item.resolved ? 'Edit note' : 'Resolve'}
                </button>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
