import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import * as client from '../api/client';
import type { PagedResultsResponse, ReconciliationSummary } from '../types/reconciliation';
import { ResultsPage } from './ResultsPage';

vi.mock('../api/client', async () => {
  const actual = await vi.importActual<typeof client>('../api/client');
  return {
    ...actual,
    getReconciliationSummary: vi.fn(),
    getReconciliationResults: vi.fn(),
    resolveMatchResult: vi.fn(),
  };
});

describe('ResultsPage', () => {
  const summary: ReconciliationSummary = {
    id: '11111111-1111-1111-1111-111111111111',
    createdAt: '2026-11-01T10:00:00Z',
    expiresAt: '2026-11-02T10:00:00Z',
    status: 'DONE',
    paymentCount: 2,
    orderCount: 2,
    matchedCount: 1,
    needsReviewCount: 0,
    amountMismatchCount: 0,
    duplicatePaymentCount: 0,
    unpaidOrderCount: 1,
    unknownPaymentCount: 0,
    resolvedCount: 0,
    unresolvedExceptionCount: 1,
    expectedTotalCentavos: 200_000,
    receivedTotalCentavos: 100_000,
    matchedTotalCentavos: 100_000,
    varianceCentavos: -100_000,
  };

  const allResults: PagedResultsResponse = {
    items: [
      {
        id: 1,
        status: 'MATCHED',
        confidence: 1,
        reason: 'Exact reference match (TXN1)',
        resolved: false,
        resolutionNote: null,
        payment: {
          id: 10,
          rowNumber: 1,
          paymentDate: '2026-11-01T10:00:00Z',
          amountCentavos: 100_000,
          reference: 'TXN-1',
          senderName: 'Juan Dela Cruz',
          channel: 'GCash',
        },
        order: {
          id: 20,
          rowNumber: 1,
          orderId: 'ORD-1',
          orderDate: '2026-11-01T09:00:00Z',
          amountCentavos: 100_000,
          buyerName: 'Juan Dela Cruz',
          expectedReference: 'TXN-1',
        },
      },
      {
        id: 2,
        status: 'UNPAID_ORDER',
        confidence: 1,
        reason: 'No matching payment found for order ORD-2',
        resolved: false,
        resolutionNote: null,
        payment: null,
        order: {
          id: 21,
          rowNumber: 2,
          orderId: 'ORD-2',
          orderDate: '2026-11-01T09:30:00Z',
          amountCentavos: 100_000,
          buyerName: 'Maria Santos',
          expectedReference: 'TXN-2',
        },
      },
    ],
    page: 0,
    size: 20,
    totalElements: 2,
    totalPages: 1,
  };

  const unpaidOnly: PagedResultsResponse = {
    items: [allResults.items[1]],
    page: 0,
    size: 20,
    totalElements: 1,
    totalPages: 1,
  };

  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(client.getReconciliationSummary).mockResolvedValue(summary);
    vi.mocked(client.getReconciliationResults).mockImplementation(async (_id, params) =>
      params.status === 'UNPAID_ORDER' ? unpaidOnly : allResults,
    );
  });

  it('filters results when clicking a status tab and resolves an exception', async () => {
    const user = userEvent.setup();
    vi.mocked(client.resolveMatchResult).mockResolvedValue({
      ...allResults.items[1],
      resolved: true,
      resolutionNote: 'Customer paid cash on delivery',
    });

    render(
      <MemoryRouter initialEntries={['/results/11111111-1111-1111-1111-111111111111']}>
        <Routes>
          <Route path="/results/:sessionId" element={<ResultsPage />} />
        </Routes>
      </MemoryRouter>,
    );

    expect(await screen.findByText('Exact reference match (TXN1)')).toBeInTheDocument();
    expect(screen.getByText('No matching payment found for order ORD-2')).toBeInTheDocument();

    await user.click(screen.getByRole('tab', { name: /unpaid order \(1\)/i }));

    await waitFor(() => {
      expect(client.getReconciliationResults).toHaveBeenLastCalledWith(
        '11111111-1111-1111-1111-111111111111',
        expect.objectContaining({ status: 'UNPAID_ORDER', page: 0 }),
      );
    });

    expect(screen.queryByText('Exact reference match (TXN1)')).not.toBeInTheDocument();
    expect(screen.getByText('No matching payment found for order ORD-2')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /resolve/i }));
    await user.type(screen.getByLabelText(/resolution note/i), 'Customer paid cash on delivery');
    await user.click(screen.getByRole('button', { name: /^save$/i }));

    await waitFor(() => {
      expect(client.resolveMatchResult).toHaveBeenCalledWith(2, {
        resolved: true,
        resolutionNote: 'Customer paid cash on delivery',
      });
    });
  });
});
