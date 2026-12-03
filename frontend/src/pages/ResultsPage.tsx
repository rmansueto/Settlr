import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import {
  ApiClientError,
  deleteReconciliation,
  getExportUrl,
  getReconciliationResults,
  getReconciliationSummary,
  resolveMatchResult,
} from '../api/client';
import { ResolveModal } from '../components/ResolveModal';
import { ResultsTable } from '../components/ResultsTable';
import { SummaryCards } from '../components/SummaryCards';
import type {
  MatchResultItem,
  MatchStatus,
  PagedResultsResponse,
  ReconciliationSummary,
} from '../types/reconciliation';
import { formatTimestamp } from '../utils/format';

type FilterStatus = 'ALL' | MatchStatus;

const PAGE_SIZE = 20;

export function ResultsPage() {
  const { sessionId } = useParams<{ sessionId: string }>();
  const navigate = useNavigate();

  const [summary, setSummary] = useState<ReconciliationSummary | null>(null);
  const [resultsPage, setResultsPage] = useState<PagedResultsResponse | null>(null);
  const [statusFilter, setStatusFilter] = useState<FilterStatus>('ALL');
  const [page, setPage] = useState(0);
  const [sortBy, setSortBy] = useState('id');
  const [sortDir, setSortDir] = useState<'asc' | 'desc'>('asc');

  const [loadingSummary, setLoadingSummary] = useState(true);
  const [loadingResults, setLoadingResults] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [editingItem, setEditingItem] = useState<MatchResultItem | null>(null);
  const [savingResolve, setSavingResolve] = useState(false);
  const [resolveError, setResolveError] = useState<string | null>(null);
  const [deleting, setDeleting] = useState(false);

  const loadSummary = useCallback(async (id: string) => {
    setLoadingSummary(true);
    try {
      const data = await getReconciliationSummary(id);
      setSummary(data);
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Unable to load session summary.');
    } finally {
      setLoadingSummary(false);
    }
  }, []);

  const loadResults = useCallback(
    async (
      id: string,
      filter: FilterStatus,
      pageNum: number,
      sort: string,
      dir: 'asc' | 'desc',
    ) => {
      setLoadingResults(true);
      try {
        const data = await getReconciliationResults(id, {
          status: filter === 'ALL' ? undefined : filter,
          page: pageNum,
          size: PAGE_SIZE,
          sort,
          dir,
        });
        setResultsPage(data);
      } catch (err) {
        setError(err instanceof ApiClientError ? err.message : 'Unable to load results.');
      } finally {
        setLoadingResults(false);
      }
    },
    [],
  );

  useEffect(() => {
    if (!sessionId) return;
    void loadSummary(sessionId);
  }, [sessionId, loadSummary]);

  useEffect(() => {
    if (!sessionId) return;
    void loadResults(sessionId, statusFilter, page, sortBy, sortDir);
  }, [sessionId, statusFilter, page, sortBy, sortDir, loadResults]);

  async function handleSaveResolve(resolved: boolean, note: string) {
    if (!editingItem || !sessionId) return;
    setSavingResolve(true);
    setResolveError(null);
    try {
      await resolveMatchResult(editingItem.id, { resolved, resolutionNote: note });
      setEditingItem(null);
      await Promise.all([
        loadSummary(sessionId),
        loadResults(sessionId, statusFilter, page, sortBy, sortDir),
      ]);
    } catch (err) {
      setResolveError(err instanceof ApiClientError ? err.message : 'Failed to save resolution.');
    } finally {
      setSavingResolve(false);
    }
  }

  async function handleDeleteSession() {
    if (!sessionId) return;
    setDeleting(true);
    setError(null);
    try {
      await deleteReconciliation(sessionId);
      navigate('/', {
        state: {
          deletedMessage: 'Session and all uploaded CSV data were deleted immediately.',
        },
      });
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Failed to delete session.');
      setDeleting(false);
    }
  }

  if (!sessionId) {
    return (
      <div className="rounded-xl border border-slate-200 bg-white p-8 text-center">
        <p className="text-sm text-slate-600">Missing session ID.</p>
        <Link to="/" className="mt-3 inline-block text-sm font-medium text-indigo-600">
          Back to upload
        </Link>
      </div>
    );
  }

  const filterTabs: { key: FilterStatus; label: string; count?: number }[] = summary
    ? [
        {
          key: 'ALL',
          label: 'All',
          count:
            summary.matchedCount +
            summary.needsReviewCount +
            summary.amountMismatchCount +
            summary.duplicatePaymentCount +
            summary.unpaidOrderCount +
            summary.unknownPaymentCount,
        },
        { key: 'MATCHED', label: 'Matched', count: summary.matchedCount },
        { key: 'NEEDS_REVIEW', label: 'Needs Review', count: summary.needsReviewCount },
        { key: 'AMOUNT_MISMATCH', label: 'Amount Mismatch', count: summary.amountMismatchCount },
        { key: 'DUPLICATE_PAYMENT', label: 'Duplicate', count: summary.duplicatePaymentCount },
        { key: 'UNPAID_ORDER', label: 'Unpaid Order', count: summary.unpaidOrderCount },
        { key: 'UNKNOWN_PAYMENT', label: 'Unknown Payment', count: summary.unknownPaymentCount },
      ]
    : [{ key: 'ALL', label: 'All' }];

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">
            Reconciliation Results
          </h1>
          {summary && (
            <p className="mt-1 text-xs text-slate-500">
              Session <code>{summary.id}</code> · Auto-expires {formatTimestamp(summary.expiresAt)}
            </p>
          )}
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <a
            href={getExportUrl(sessionId)}
            download
            className="inline-flex items-center rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm font-medium text-slate-700 shadow-sm hover:bg-slate-50"
          >
            Export exceptions CSV
          </a>
          <button
            type="button"
            onClick={handleDeleteSession}
            disabled={deleting}
            className="inline-flex items-center rounded-lg border border-rose-200 bg-rose-50 px-4 py-2 text-sm font-medium text-rose-700 hover:bg-rose-100 disabled:opacity-50"
          >
            {deleting ? 'Deleting...' : 'Delete my data now'}
          </button>
        </div>
      </div>

      {error && (
        <div
          role="alert"
          className="rounded-lg border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-800"
        >
          {error}
        </div>
      )}

      {loadingSummary && !summary ? (
        <div className="rounded-xl border border-slate-200 bg-white p-6 text-sm text-slate-500">
          Loading summary...
        </div>
      ) : (
        summary && <SummaryCards summary={summary} />
      )}

      <div className="flex flex-wrap items-center justify-between gap-3">
        <div role="tablist" aria-label="Filter results by status" className="flex flex-wrap gap-2">
          {filterTabs.map((tab) => {
            const active = statusFilter === tab.key;
            return (
              <button
                key={tab.key}
                type="button"
                role="tab"
                aria-selected={active}
                onClick={() => {
                  setStatusFilter(tab.key);
                  setPage(0);
                }}
                className={`rounded-full px-3 py-1.5 text-xs font-medium transition-colors ${
                  active
                    ? 'bg-slate-900 text-white'
                    : 'bg-white text-slate-700 ring-1 ring-slate-200 hover:bg-slate-50'
                }`}
              >
                {tab.label}
                {tab.count !== undefined ? ` (${tab.count})` : ''}
              </button>
            );
          })}
        </div>

        <div className="flex items-center gap-2 text-xs">
          <label htmlFor="sort-by" className="font-medium text-slate-600">
            Sort:
          </label>
          <select
            id="sort-by"
            value={sortBy}
            onChange={(e) => {
              setSortBy(e.target.value);
              setPage(0);
            }}
            className="rounded-md border border-slate-300 bg-white px-2.5 py-1.5 text-xs text-slate-800"
          >
            <option value="id">Default order</option>
            <option value="status">Status</option>
            <option value="confidence">Confidence</option>
            <option value="resolved">Resolved</option>
          </select>
          <select
            aria-label="Sort direction"
            value={sortDir}
            onChange={(e) => {
              setSortDir(e.target.value as 'asc' | 'desc');
              setPage(0);
            }}
            className="rounded-md border border-slate-300 bg-white px-2.5 py-1.5 text-xs text-slate-800"
          >
            <option value="asc">Asc</option>
            <option value="desc">Desc</option>
          </select>
        </div>
      </div>

      <ResultsTable
        items={resultsPage?.items ?? []}
        loading={loadingResults}
        onResolveClick={(item) => {
          setResolveError(null);
          setEditingItem(item);
        }}
      />

      {resultsPage && resultsPage.totalPages > 1 && (
        <div className="flex items-center justify-between text-xs text-slate-600">
          <span>
            Page {resultsPage.page + 1} of {resultsPage.totalPages} ({resultsPage.totalElements}{' '}
            items)
          </span>
          <div className="flex gap-2">
            <button
              type="button"
              disabled={resultsPage.page === 0}
              onClick={() => setPage((p) => Math.max(0, p - 1))}
              className="rounded-md border border-slate-300 bg-white px-3 py-1.5 font-medium hover:bg-slate-50 disabled:opacity-50"
            >
              Previous
            </button>
            <button
              type="button"
              disabled={resultsPage.page + 1 >= resultsPage.totalPages}
              onClick={() => setPage((p) => p + 1)}
              className="rounded-md border border-slate-300 bg-white px-3 py-1.5 font-medium hover:bg-slate-50 disabled:opacity-50"
            >
              Next
            </button>
          </div>
        </div>
      )}

      {editingItem && (
        <ResolveModal
          item={editingItem}
          saving={savingResolve}
          error={resolveError}
          onSave={handleSaveResolve}
          onClose={() => setEditingItem(null)}
        />
      )}
    </div>
  );
}
