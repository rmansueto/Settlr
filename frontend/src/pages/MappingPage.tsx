import { useState, type FormEvent } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { ApiClientError, createReconciliation } from '../api/client';
import { MappingSection, type MappingFieldDefinition } from '../components/MappingSection';
import type {
  MappingNavigationState,
  OrderColumnMapping,
  PaymentColumnMapping,
} from '../types/reconciliation';
import { suggestOrderMapping, suggestPaymentMapping } from '../utils/mappingSuggest';

const PAYMENT_FIELDS: MappingFieldDefinition[] = [
  { key: 'paymentDate', label: 'Payment Date', required: true },
  { key: 'amount', label: 'Amount', required: true },
  { key: 'reference', label: 'Reference / Txn ID', required: false },
  { key: 'senderName', label: 'Sender Name', required: false },
  { key: 'channel', label: 'Channel (GCash / Maya / Bank)', required: false },
];

const ORDER_FIELDS: MappingFieldDefinition[] = [
  { key: 'orderId', label: 'Order ID', required: true },
  { key: 'orderDate', label: 'Order Date', required: true },
  { key: 'amount', label: 'Order Amount', required: true },
  { key: 'buyerName', label: 'Buyer Name', required: false },
  { key: 'expectedReference', label: 'Expected Reference', required: false },
];

interface MappingPageProps {
  initialState?: MappingNavigationState;
}

export function MappingPage({ initialState }: MappingPageProps) {
  const location = useLocation();
  const navigate = useNavigate();
  const state = initialState ?? (location.state as MappingNavigationState | null);

  const [paymentMap, setPaymentMap] = useState<Record<string, string>>(() =>
    state ? { ...suggestPaymentMapping(state.paymentsPreview.headers) } : {},
  );
  const [orderMap, setOrderMap] = useState<Record<string, string>>(() =>
    state ? { ...suggestOrderMapping(state.ordersPreview.headers) } : {},
  );

  const [showSettings, setShowSettings] = useState(false);
  const [dateWindowDays, setDateWindowDays] = useState('3');
  const [amountToleranceCentavos, setAmountToleranceCentavos] = useState('0');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  if (!state) {
    return (
      <div className="rounded-xl border border-slate-200 bg-white p-8 text-center">
        <h1 className="text-lg font-semibold text-slate-900">No CSV files loaded</h1>
        <p className="mt-2 text-sm text-slate-600">
          Please upload your payments and orders CSV files first.
        </p>
        <Link
          to="/"
          className="mt-4 inline-flex rounded-lg bg-slate-900 px-4 py-2 text-sm font-semibold text-white hover:bg-slate-700"
        >
          Back to upload
        </Link>
      </div>
    );
  }

  const activeState = state;

  function validateRequiredMappings(): boolean {
    if (!paymentMap.paymentDate || !paymentMap.amount) {
      setError('Please map all required Payment columns (Payment Date and Amount).');
      return false;
    }
    if (!orderMap.orderId || !orderMap.orderDate || !orderMap.amount) {
      setError('Please map all required Order columns (Order ID, Order Date, and Order Amount).');
      return false;
    }
    return true;
  }

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setError(null);
    if (!validateRequiredMappings()) {
      return;
    }

    const paymentsMapping: PaymentColumnMapping = {
      paymentDate: paymentMap.paymentDate,
      amount: paymentMap.amount,
      reference: paymentMap.reference || undefined,
      senderName: paymentMap.senderName || undefined,
      channel: paymentMap.channel || undefined,
    };

    const ordersMapping: OrderColumnMapping = {
      orderId: orderMap.orderId,
      orderDate: orderMap.orderDate,
      amount: orderMap.amount,
      buyerName: orderMap.buyerName || undefined,
      expectedReference: orderMap.expectedReference || undefined,
    };

    setLoading(true);
    try {
      const response = await createReconciliation(
        activeState.paymentsFile,
        activeState.ordersFile,
        { payments: paymentsMapping, orders: ordersMapping },
        {
          dateWindowDays: Number(dateWindowDays) || 3,
          amountToleranceCentavos: Number(amountToleranceCentavos) || 0,
        },
      );
      navigate(`/results/${response.sessionId}`);
    } catch (err) {
      if (err instanceof ApiClientError) {
        setError(err.message);
      } else {
        setError('Failed to run reconciliation. Please try again.');
      }
    } finally {
      setLoading(false);
    }
  }

  return (
    <form onSubmit={handleSubmit} className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">Map CSV Columns</h1>
          <p className="mt-1 text-sm text-slate-600">
            Verify or adjust the auto-detected columns before running reconciliation.
          </p>
        </div>
        <Link to="/" className="text-sm font-medium text-slate-600 hover:text-slate-900">
          ← Choose different files
        </Link>
      </div>

      {error && (
        <div
          role="alert"
          className="rounded-lg border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-800"
        >
          {error}
        </div>
      )}

      <MappingSection
        title="Payments Columns"
        filename={activeState.paymentsFile.name}
        preview={activeState.paymentsPreview}
        fields={PAYMENT_FIELDS}
        mapping={paymentMap}
        onChange={(key, header) => setPaymentMap((prev) => ({ ...prev, [key]: header }))}
      />

      <MappingSection
        title="Orders Columns"
        filename={activeState.ordersFile.name}
        preview={activeState.ordersPreview}
        fields={ORDER_FIELDS}
        mapping={orderMap}
        onChange={(key, header) => setOrderMap((prev) => ({ ...prev, [key]: header }))}
      />

      <div className="rounded-xl border border-slate-200 bg-white p-4">
        <button
          type="button"
          onClick={() => setShowSettings((prev) => !prev)}
          className="text-sm font-medium text-slate-700 hover:text-slate-900"
        >
          {showSettings ? '▾ Hide matching settings' : '▸ Matching settings (optional)'}
        </button>

        {showSettings && (
          <div className="mt-4 grid gap-4 sm:grid-cols-2">
            <div>
              <label
                htmlFor="date-window-days"
                className="block text-sm font-medium text-slate-700"
              >
                Date window (days after order)
              </label>
              <input
                id="date-window-days"
                type="number"
                min={0}
                max={30}
                value={dateWindowDays}
                onChange={(e) => setDateWindowDays(e.target.value)}
                className="mt-1 w-full rounded-md border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label
                htmlFor="amount-tolerance"
                className="block text-sm font-medium text-slate-700"
              >
                Amount tolerance (centavos)
              </label>
              <input
                id="amount-tolerance"
                type="number"
                min={0}
                value={amountToleranceCentavos}
                onChange={(e) => setAmountToleranceCentavos(e.target.value)}
                className="mt-1 w-full rounded-md border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
          </div>
        )}
      </div>

      <div className="flex items-center gap-3">
        <button
          type="submit"
          disabled={loading}
          className="inline-flex items-center rounded-lg bg-slate-900 px-5 py-2.5 text-sm font-semibold text-white shadow-sm hover:bg-slate-700 disabled:cursor-not-allowed disabled:opacity-50"
        >
          {loading ? 'Running matching...' : 'Run reconciliation'}
        </button>
      </div>
    </form>
  );
}
