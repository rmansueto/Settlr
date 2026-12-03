export type MatchStatus =
  | 'MATCHED'
  | 'NEEDS_REVIEW'
  | 'AMOUNT_MISMATCH'
  | 'DUPLICATE_PAYMENT'
  | 'UNPAID_ORDER'
  | 'UNKNOWN_PAYMENT';

export type SessionStatus = 'PROCESSING' | 'DONE' | 'FAILED';

export interface ApiErrorBody {
  error: string;
  message: string;
}

export interface CsvPreview {
  headers: string[];
  rows: string[][];
  delimiter: string;
}

export interface PaymentColumnMapping {
  paymentDate: string;
  amount: string;
  reference?: string;
  senderName?: string;
  channel?: string;
}

export interface OrderColumnMapping {
  orderId: string;
  orderDate: string;
  amount: string;
  buyerName?: string;
  expectedReference?: string;
}

export interface ReconciliationMappingRequest {
  payments: PaymentColumnMapping;
  orders: OrderColumnMapping;
}

export interface MatchingSettingsRequest {
  dateWindowDays?: number;
  amountToleranceCentavos?: number;
  nameMatchThreshold?: number;
  nameReviewThreshold?: number;
  duplicateWindowHours?: number;
}

export interface CreateReconciliationResponse {
  sessionId: string;
  status: SessionStatus;
  createdAt: string;
  expiresAt: string;
  paymentCount: number;
  orderCount: number;
}

export interface ReconciliationSummary {
  id: string;
  createdAt: string;
  expiresAt: string;
  status: SessionStatus;
  paymentCount: number;
  orderCount: number;
  matchedCount: number;
  needsReviewCount: number;
  amountMismatchCount: number;
  duplicatePaymentCount: number;
  unpaidOrderCount: number;
  unknownPaymentCount: number;
  resolvedCount: number;
  unresolvedExceptionCount: number;
  expectedTotalCentavos: number;
  receivedTotalCentavos: number;
  matchedTotalCentavos: number;
  varianceCentavos: number;
}

export interface PaymentSummary {
  id: number;
  rowNumber: number;
  paymentDate: string;
  amountCentavos: number;
  reference: string | null;
  senderName: string | null;
  channel: string | null;
}

export interface OrderSummary {
  id: number;
  rowNumber: number;
  orderId: string;
  orderDate: string;
  amountCentavos: number;
  buyerName: string | null;
  expectedReference: string | null;
}

export interface MatchResultItem {
  id: number;
  status: MatchStatus;
  confidence: number;
  reason: string;
  resolved: boolean;
  resolutionNote: string | null;
  payment: PaymentSummary | null;
  order: OrderSummary | null;
}

export interface PagedResultsResponse {
  items: MatchResultItem[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface ResolveResultRequest {
  resolved: boolean;
  resolutionNote?: string;
}

export interface MappingNavigationState {
  paymentsFile: File;
  ordersFile: File;
  paymentsPreview: CsvPreview;
  ordersPreview: CsvPreview;
}
