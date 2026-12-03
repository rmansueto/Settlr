import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import * as client from '../api/client';
import type { MappingNavigationState } from '../types/reconciliation';
import { MappingPage } from './MappingPage';

vi.mock('../api/client', async () => {
  const actual = await vi.importActual<typeof client>('../api/client');
  return {
    ...actual,
    createReconciliation: vi.fn(),
  };
});

describe('MappingPage', () => {
  const sampleState: MappingNavigationState = {
    paymentsFile: new File(['payment_date,amount\n2026-11-01,100.00\n'], 'payments.csv', {
      type: 'text/csv',
    }),
    ordersFile: new File(['order_id,order_date,amount\nORD-1,2026-11-01,100.00\n'], 'orders.csv', {
      type: 'text/csv',
    }),
    paymentsPreview: {
      headers: ['payment_date', 'amount', 'reference', 'sender_name', 'channel'],
      rows: [['2026-11-01', '100.00', 'TXN-1', 'Juan Dela Cruz', 'GCash']],
      delimiter: ',',
    },
    ordersPreview: {
      headers: ['order_id', 'order_date', 'amount', 'buyer_name', 'expected_reference'],
      rows: [['ORD-1', '2026-11-01', '100.00', 'Juan Dela Cruz', 'TXN-1']],
      delimiter: ',',
    },
  };

  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('auto-suggests header mappings, previews rows, and submits reconciliation', async () => {
    const user = userEvent.setup();
    vi.mocked(client.createReconciliation).mockResolvedValue({
      sessionId: 'sess-123',
      status: 'DONE',
      createdAt: '2026-11-01T10:00:00Z',
      expiresAt: '2026-11-02T10:00:00Z',
      paymentCount: 1,
      orderCount: 1,
    });

    render(
      <MemoryRouter initialEntries={['/mapping']}>
        <Routes>
          <Route path="/mapping" element={<MappingPage initialState={sampleState} />} />
          <Route path="/results/:sessionId" element={<div>Results View</div>} />
        </Routes>
      </MemoryRouter>,
    );

    expect(screen.getByLabelText(/payment date/i)).toHaveValue('payment_date');
    expect(screen.getByLabelText(/order id/i)).toHaveValue('order_id');
    expect(screen.getAllByText('Juan Dela Cruz')).toHaveLength(2);

    await user.click(screen.getByRole('button', { name: /run reconciliation/i }));

    await waitFor(() => {
      expect(client.createReconciliation).toHaveBeenCalledTimes(1);
    });
    expect(await screen.findByText('Results View')).toBeInTheDocument();
  });
});
