import { useState, type FormEvent } from 'react';
import type { MatchResultItem } from '../types/reconciliation';

interface ResolveModalProps {
  item: MatchResultItem;
  saving: boolean;
  error: string | null;
  onSave: (resolved: boolean, note: string) => void;
  onClose: () => void;
}

export function ResolveModal({ item, saving, error, onSave, onClose }: ResolveModalProps) {
  const [resolved, setResolved] = useState<boolean>(item.resolved || true);
  const [note, setNote] = useState(item.resolutionNote ?? '');

  function handleSubmit(event: FormEvent) {
    event.preventDefault();
    onSave(resolved, note);
  }

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-labelledby="resolve-modal-title"
      className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4"
    >
      <div className="w-full max-w-md rounded-xl bg-white p-6 shadow-xl">
        <h2 id="resolve-modal-title" className="text-lg font-semibold text-slate-900">
          Update Resolution
        </h2>
        <p className="mt-1 text-xs text-slate-600">{item.reason}</p>

        {error && (
          <div role="alert" className="mt-3 rounded-md bg-rose-50 px-3 py-2 text-xs text-rose-800">
            {error}
          </div>
        )}

        <form onSubmit={handleSubmit} className="mt-4 space-y-4">
          <label className="flex items-center gap-2 text-sm font-medium text-slate-800">
            <input
              type="checkbox"
              checked={resolved}
              onChange={(e) => setResolved(e.target.checked)}
              className="h-4 w-4 rounded border-slate-300"
            />
            Mark as resolved
          </label>

          <div>
            <label htmlFor="resolution-note" className="block text-sm font-medium text-slate-700">
              Resolution note
            </label>
            <textarea
              id="resolution-note"
              rows={3}
              maxLength={1000}
              value={note}
              onChange={(e) => setNote(e.target.value)}
              placeholder="e.g. Customer confirmed second payment was refunded."
              className="mt-1 w-full rounded-md border border-slate-300 px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
            />
          </div>

          <div className="flex justify-end gap-2">
            <button
              type="button"
              onClick={onClose}
              disabled={saving}
              className="rounded-lg border border-slate-300 bg-white px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={saving}
              className="rounded-lg bg-slate-900 px-4 py-2 text-sm font-semibold text-white hover:bg-slate-700 disabled:opacity-50"
            >
              {saving ? 'Saving...' : 'Save'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
