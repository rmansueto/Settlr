import { useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { ApiClientError, previewCsv } from '../api/client';
import { FileDropZone } from '../components/FileDropZone';
import type { MappingNavigationState } from '../types/reconciliation';

interface UploadLocationState {
  deletedMessage?: string;
}

export function UploadPage() {
  const navigate = useNavigate();
  const location = useLocation();
  const locationState = location.state as UploadLocationState | null;

  const [paymentsFile, setPaymentsFile] = useState<File | null>(null);
  const [ordersFile, setOrdersFile] = useState<File | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function proceedWithFiles(pFile: File, oFile: File) {
    setLoading(true);
    setError(null);
    try {
      const [paymentsPreview, ordersPreview] = await Promise.all([
        previewCsv(pFile),
        previewCsv(oFile),
      ]);
      const navState: MappingNavigationState = {
        paymentsFile: pFile,
        ordersFile: oFile,
        paymentsPreview,
        ordersPreview,
      };
      navigate('/mapping', { state: navState });
    } catch (err) {
      if (err instanceof ApiClientError) {
        setError(err.message);
      } else {
        setError('Unable to preview CSV files. Please check that the backend is running.');
      }
    } finally {
      setLoading(false);
    }
  }

  async function handleContinue() {
    if (!paymentsFile || !ordersFile) {
      setError('Please select both a payments CSV and an orders CSV.');
      return;
    }
    await proceedWithFiles(paymentsFile, ordersFile);
  }

  async function handleTrySampleData() {
    setLoading(true);
    setError(null);
    try {
      const [paymentsRes, ordersRes] = await Promise.all([
        fetch('/sample-data/payments.csv'),
        fetch('/sample-data/orders.csv'),
      ]);
      if (!paymentsRes.ok || !ordersRes.ok) {
        throw new Error('Sample CSV files could not be loaded.');
      }
      const [paymentsBlob, ordersBlob] = await Promise.all([paymentsRes.blob(), ordersRes.blob()]);
      const samplePayments = new File([paymentsBlob], 'sample-payments.csv', { type: 'text/csv' });
      const sampleOrders = new File([ordersBlob], 'sample-orders.csv', { type: 'text/csv' });
      await proceedWithFiles(samplePayments, sampleOrders);
    } catch (err) {
      if (err instanceof ApiClientError) {
        setError(err.message);
      } else if (err instanceof Error) {
        setError(err.message);
      } else {
        setError('Unable to load sample data.');
      }
      setLoading(false);
    }
  }

  return (
    <div className="space-y-6">
      <div className="space-y-2">
        <h1 className="text-2xl font-bold tracking-tight text-slate-900 sm:text-3xl">
          Reconcile Payments &amp; Orders
        </h1>
        <p className="max-w-2xl text-sm text-slate-600">
          Upload your e-wallet or bank statement CSV alongside your orders CSV. Map your columns on
          the next step and get a full exception report in seconds.
        </p>
      </div>

      {locationState?.deletedMessage && (
        <div
          role="status"
          className="rounded-lg border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-800"
        >
          {locationState.deletedMessage}
        </div>
      )}

      {error && (
        <div
          role="alert"
          className="rounded-lg border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-800"
        >
          {error}
        </div>
      )}

      <div className="grid gap-6 md:grid-cols-2">
        <FileDropZone
          label="1. Payments Statement CSV"
          description="Your GCash, Maya, or bank transaction export."
          file={paymentsFile}
          onFileSelect={setPaymentsFile}
        />
        <FileDropZone
          label="2. Orders List CSV"
          description="Your seller order sheet with order IDs and amounts."
          file={ordersFile}
          onFileSelect={setOrdersFile}
        />
      </div>

      <div className="flex flex-wrap items-center gap-3">
        <button
          type="button"
          onClick={handleContinue}
          disabled={loading || !paymentsFile || !ordersFile}
          className="inline-flex items-center rounded-lg bg-slate-900 px-5 py-2.5 text-sm font-semibold text-white shadow-sm hover:bg-slate-700 disabled:cursor-not-allowed disabled:opacity-50"
        >
          {loading ? 'Reading CSVs...' : 'Continue to column mapping'}
        </button>

        <button
          type="button"
          onClick={handleTrySampleData}
          disabled={loading}
          className="inline-flex items-center rounded-lg border border-slate-300 bg-white px-4 py-2.5 text-sm font-medium text-slate-700 shadow-sm hover:bg-slate-50 disabled:cursor-not-allowed disabled:opacity-50"
        >
          Try with sample data
        </button>
      </div>
    </div>
  );
}
