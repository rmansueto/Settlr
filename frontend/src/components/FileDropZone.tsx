import { useId, useState, type ChangeEvent, type DragEvent } from 'react';

interface FileDropZoneProps {
  label: string;
  description: string;
  file: File | null;
  onFileSelect: (file: File | null) => void;
}

export function FileDropZone({ label, description, file, onFileSelect }: FileDropZoneProps) {
  const inputId = useId();
  const [dragging, setDragging] = useState(false);

  function handleChange(event: ChangeEvent<HTMLInputElement>) {
    const selected = event.target.files?.[0] ?? null;
    onFileSelect(selected);
  }

  function handleDrop(event: DragEvent<HTMLDivElement>) {
    event.preventDefault();
    setDragging(false);
    const dropped = event.dataTransfer.files?.[0] ?? null;
    if (dropped) {
      onFileSelect(dropped);
    }
  }

  return (
    <div
      onDragOver={(e) => {
        e.preventDefault();
        setDragging(true);
      }}
      onDragLeave={() => setDragging(false)}
      onDrop={handleDrop}
      className={`rounded-xl border-2 border-dashed p-6 transition-colors ${
        dragging
          ? 'border-indigo-500 bg-indigo-50/60'
          : file
            ? 'border-emerald-400 bg-emerald-50/40'
            : 'border-slate-300 bg-white hover:border-slate-400'
      }`}
    >
      <div className="flex flex-col gap-3">
        <div>
          <label htmlFor={inputId} className="block text-base font-semibold text-slate-900">
            {label}
          </label>
          <p className="mt-1 text-sm text-slate-600">{description}</p>
        </div>

        <input
          id={inputId}
          type="file"
          accept=".csv,text/csv"
          onChange={handleChange}
          className="block w-full text-sm text-slate-600 file:mr-4 file:rounded-md file:border-0 file:bg-slate-900 file:px-3 file:py-2 file:text-sm file:font-medium file:text-white hover:file:bg-slate-700"
        />

        {file ? (
          <div className="flex items-center justify-between gap-2 rounded-md bg-white px-3 py-2 text-xs text-slate-700 ring-1 ring-slate-200">
            <span className="truncate font-medium" title={file.name}>
              {file.name} ({Math.max(1, Math.round(file.size / 1024))} KB)
            </span>
            <button
              type="button"
              onClick={() => onFileSelect(null)}
              className="shrink-0 font-medium text-rose-600 hover:text-rose-800"
            >
              Remove
            </button>
          </div>
        ) : (
          <p className="text-xs text-slate-500">CSV only, up to 2 MB and 5,000 rows.</p>
        )}
      </div>
    </div>
  );
}
