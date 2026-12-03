import type { OrderColumnMapping, PaymentColumnMapping } from '../types/reconciliation';

function normalizeHeader(header: string): string {
  return header.toLowerCase().replace(/[^a-z0-9]/g, '');
}

function findMatchingHeader(headers: string[], candidates: string[], used: Set<string>): string {
  for (const candidate of candidates) {
    const match = headers.find((h) => !used.has(h) && normalizeHeader(h) === candidate);
    if (match) {
      used.add(match);
      return match;
    }
  }
  for (const candidate of candidates) {
    const match = headers.find((h) => !used.has(h) && normalizeHeader(h).includes(candidate));
    if (match) {
      used.add(match);
      return match;
    }
  }
  return '';
}

export function suggestPaymentMapping(headers: string[]): PaymentColumnMapping {
  const used = new Set<string>();
  return {
    paymentDate: findMatchingHeader(
      headers,
      ['paymentdate', 'paidat', 'transactiondate', 'txndate', 'date', 'timestamp'],
      used,
    ),
    amount: findMatchingHeader(headers, ['amount', 'total', 'paidamount', 'value'], used),
    reference: findMatchingHeader(
      headers,
      ['reference', 'referenceno', 'refno', 'ref', 'txnref', 'transactionid', 'txnid'],
      used,
    ),
    senderName: findMatchingHeader(
      headers,
      ['sendername', 'sender', 'payername', 'payer', 'from', 'name'],
      used,
    ),
    channel: findMatchingHeader(headers, ['channel', 'wallet', 'method', 'source', 'bank'], used),
  };
}

export function suggestOrderMapping(headers: string[]): OrderColumnMapping {
  const used = new Set<string>();
  return {
    orderId: findMatchingHeader(headers, ['orderid', 'orderno', 'ordernumber', 'id'], used),
    orderDate: findMatchingHeader(
      headers,
      ['orderdate', 'createdat', 'orderedat', 'date', 'timestamp'],
      used,
    ),
    amount: findMatchingHeader(
      headers,
      ['amount', 'ordertotal', 'total', 'expectedamount', 'price'],
      used,
    ),
    buyerName: findMatchingHeader(
      headers,
      ['buyername', 'buyer', 'customername', 'customer', 'name'],
      used,
    ),
    expectedReference: findMatchingHeader(
      headers,
      ['expectedreference', 'expectedref', 'reference', 'refno', 'ref'],
      used,
    ),
  };
}
