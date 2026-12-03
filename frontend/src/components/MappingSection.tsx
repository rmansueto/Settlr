import type { CsvPreview } from '../types/reconciliation';

export interface MappingFieldDefinition {
  key: string;
  label: string;
  required: boolean;
}

interface MappingSectionProps {
  title: string;
  filename: string;
  preview: CsvPreview;
  fields: MappingFieldDefinition[];
  mapping: Record<string, string>;
  onChange: (fieldKey: string, header: string) => void;
}

export function MappingSection({
  title,
  filename,
  preview,
  fields,
  mapping,
  onChange,
}: MappingSectionProps) {
  return (
    <section className="rounded-xl border border-slate-200 bg-white p-5 shadow-sm">
      <div className="mb-4 flex flex-wrap items-baseline justify-between gap-2">
        <h2 className="text-lg font-semibold text-slate-900">{title}</h2>
        <span className="text-xs text-slate-500">
          File: <strong className="font-medium text-slate-700">{filename}</strong> (delimiter{' '}
          <code>{preview.delimiter}</code>)
        </span>
      </div>

      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
        {fields.map((field) => {
          const selectId = `${title.toLowerCase().replace(/\s+/g, '-')}-${field.key}`;
          return (
            <div key={field.key} className="flex flex-col gap-1.5">
              <label htmlFor={selectId} className="text-sm font-medium text-slate-800">
                {field.label}{' '}
                {field.required ? (
                  <span className="text-rose-600" aria-label="required">
                    *
                  </span>
                ) : (
                  <span className="text-xs font-normal text-slate-500">(optional)</span>
                )}
              </label>
              <select
                id={selectId}
                value={mapping[field.key] ?? ''}
                onChange={(e) => onChange(field.key, e.target.value)}
                required={field.required}
                className="rounded-md border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
              >
                <option value="">{field.required ? 'Select column...' : '— Skip —'}</option>
                {preview.headers.map((header) => (
                  <option key={header} value={header}>
                    {header}
                  </option>
                ))}
              </select>
            </div>
          );
        })}
      </div>

      <div className="mt-5">
        <h3 className="mb-2 text-xs font-semibold uppercase tracking-wide text-slate-500">
          Preview (first {preview.rows.length} rows)
        </h3>
        {preview.rows.length === 0 ? (
          <p className="rounded-md bg-slate-50 p-3 text-sm text-slate-500">
            No data rows found in this file (header only).
          </p>
        ) : (
          <div className="overflow-x-auto rounded-lg border border-slate-200">
            <table className="min-w-full divide-y divide-slate-200 text-left text-xs">
              <thead className="bg-slate-50">
                <tr>
                  {preview.headers.map((header) => (
                    <th
                      key={header}
                      className="whitespace-nowrap px-3 py-2 font-semibold text-slate-700"
                    >
                      {header}
                    </th>
                  ))}
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100 bg-white">
                {preview.rows.map((row, rowIdx) => (
                  <tr key={rowIdx}>
                    {preview.headers.map((header, colIdx) => (
                      <td
                        key={`${rowIdx}-${header}`}
                        className="max-w-[200px] truncate px-3 py-2 text-slate-700"
                        title={row[colIdx] ?? ''}
                      >
                        {row[colIdx] ?? ''}
                      </td>
                    ))}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </section>
  );
}
