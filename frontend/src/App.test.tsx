import { render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { describe, expect, it } from 'vitest';
import App from './App';

describe('App', () => {
  it('renders the Settlr heading and navigation', () => {
    render(
      <MemoryRouter>
        <App />
      </MemoryRouter>,
    );

    expect(screen.getByText('Settlr')).toBeInTheDocument();
    expect(
      screen.getByRole('heading', { name: /reconcile payments & orders/i }),
    ).toBeInTheDocument();
  });
});
