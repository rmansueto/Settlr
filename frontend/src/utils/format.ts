import type { MatchStatus } from '../types/reconciliation';

export function formatPhp(centavos: number): string {
  const negative = centavos < 0;
  const pesos = Math.abs(centavos) / 100;
  const formatted = pesos.toLocaleString('en-PH', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  });
  return `${negative ? '-' : ''}₱${formatted}`;
}

export function formatTimestamp(iso: string): string {
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) {
    return iso;
  }
  return date.toLocaleString('en-PH', {
    year: 'numeric',
    month: 'short',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
  });
}

export const STATUS_LABELS: Record<MatchStatus, string> = {
  MATCHED: 'Matched',
  NEEDS_REVIEW: 'Needs Review',
  AMOUNT_MISMATCH: 'Amount Mismatch',
  DUPLICATE_PAYMENT: 'Duplicate Payment',
  UNPAID_ORDER: 'Unpaid Order',
  UNKNOWN_PAYMENT: 'Unknown Payment',
};

export const STATUS_BADGE_CLASSES: Record<MatchStatus, string> = {
  MATCHED: 'bg-emerald-50 text-emerald-700 ring-emerald-600/20',
  NEEDS_REVIEW: 'bg-amber-50 text-amber-800 ring-amber-600/20',
  AMOUNT_MISMATCH: 'bg-orange-50 text-orange-800 ring-orange-600/20',
  DUPLICATE_PAYMENT: 'bg-purple-50 text-purple-700 ring-purple-600/20',
  UNPAID_ORDER: 'bg-rose-50 text-rose-700 ring-rose-600/20',
  UNKNOWN_PAYMENT: 'bg-slate-100 text-slate-700 ring-slate-600/20',
};
