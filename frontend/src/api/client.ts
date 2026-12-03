import type {
  ApiErrorBody,
  CreateReconciliationResponse,
  CsvPreview,
  MatchResultItem,
  MatchStatus,
  MatchingSettingsRequest,
  PagedResultsResponse,
  ReconciliationMappingRequest,
  ReconciliationSummary,
  ResolveResultRequest,
} from '../types/reconciliation';

const API_BASE_URL =
  (import.meta.env.VITE_API_BASE_URL as string | undefined) ?? 'http://localhost:8080/api';

export class ApiClientError extends Error {
  readonly code: string;
  readonly status: number;

  constructor(code: string, message: string, status: number) {
    super(message);
    this.code = code;
    this.status = status;
  }
}

async function handleResponse<T>(response: Response): Promise<T> {
  if (!response.ok) {
    let code = 'REQUEST_FAILED';
    let message = `Request failed with status ${response.status}`;
    try {
      const body = (await response.json()) as Partial<ApiErrorBody>;
      if (body.error) code = body.error;
      if (body.message) message = body.message;
    } catch {
      // keep fallback message
    }
    throw new ApiClientError(code, message, response.status);
  }
  return (await response.json()) as T;
}

export async function previewCsv(file: File): Promise<CsvPreview> {
  const formData = new FormData();
  formData.append('file', file);
  const response = await fetch(`${API_BASE_URL}/uploads/preview`, {
    method: 'POST',
    body: formData,
  });
  return handleResponse<CsvPreview>(response);
}

export async function createReconciliation(
  paymentsFile: File,
  ordersFile: File,
  mapping: ReconciliationMappingRequest,
  settings?: MatchingSettingsRequest,
): Promise<CreateReconciliationResponse> {
  const formData = new FormData();
  formData.append('payments', paymentsFile);
  formData.append('orders', ordersFile);
  formData.append('mapping', JSON.stringify(mapping));
  if (settings) {
    formData.append('settings', JSON.stringify(settings));
  }

  const response = await fetch(`${API_BASE_URL}/reconciliations`, {
    method: 'POST',
    body: formData,
  });
  return handleResponse<CreateReconciliationResponse>(response);
}

export async function getReconciliationSummary(sessionId: string): Promise<ReconciliationSummary> {
  const response = await fetch(`${API_BASE_URL}/reconciliations/${encodeURIComponent(sessionId)}`);
  return handleResponse<ReconciliationSummary>(response);
}

export async function getReconciliationResults(
  sessionId: string,
  params: {
    status?: MatchStatus;
    page?: number;
    size?: number;
    sort?: string;
    dir?: 'asc' | 'desc';
  },
): Promise<PagedResultsResponse> {
  const search = new URLSearchParams();
  if (params.status) search.set('status', params.status);
  if (params.page !== undefined) search.set('page', String(params.page));
  if (params.size !== undefined) search.set('size', String(params.size));
  if (params.sort) search.set('sort', params.sort);
  if (params.dir) search.set('dir', params.dir);

  const response = await fetch(
    `${API_BASE_URL}/reconciliations/${encodeURIComponent(sessionId)}/results?${search.toString()}`,
  );
  return handleResponse<PagedResultsResponse>(response);
}

export async function resolveMatchResult(
  resultId: number,
  body: ResolveResultRequest,
): Promise<MatchResultItem> {
  const response = await fetch(`${API_BASE_URL}/results/${resultId}`, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  });
  return handleResponse<MatchResultItem>(response);
}

export function getExportUrl(sessionId: string): string {
  return `${API_BASE_URL}/reconciliations/${encodeURIComponent(sessionId)}/export`;
}

export async function deleteReconciliation(sessionId: string): Promise<void> {
  const response = await fetch(`${API_BASE_URL}/reconciliations/${encodeURIComponent(sessionId)}`, {
    method: 'DELETE',
  });
  if (!response.ok) {
    let code = 'DELETE_FAILED';
    let message = `Failed to delete session (${response.status})`;
    try {
      const body = (await response.json()) as Partial<ApiErrorBody>;
      if (body.error) code = body.error;
      if (body.message) message = body.message;
    } catch {
      // keep fallback
    }
    throw new ApiClientError(code, message, response.status);
  }
}
