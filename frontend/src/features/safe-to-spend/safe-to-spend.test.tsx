import { act, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { mockFetch, renderWithProviders } from '@/test/utils';
import { announceExpense, type Transaction } from '@/features/transactions/api';
import type { CashFlow, SafeToSpend } from './api';
import { ExpenseNotice } from './components/ExpenseNotice';
import { SafeToSpendPage } from './pages/SafeToSpendPage';
import { chartPoints, untilIncome } from './utils';

const limit: SafeToSpend = {
  perDay: 700, available: 7000, shortfall: 0, balance: 25000, fixedPayments: 12000, reserved: 0, savings: 5000, buffer: 1000,
  days: 10, nextIncome: '2026-12-31', nextIncomeName: 'Salary', assumed: false, spentToday: 350,
};
const overview: CashFlow = {
  safeToSpend: limit,
  actual: [{ date: '2026-12-20', balance: 26000 }, { date: '2026-12-21', balance: 25000 }],
  projected: [{ date: '2026-12-22', balance: 12400 }, { date: '2026-12-23', balance: 11800 }],
  bills: [{ date: '2026-12-22', name: 'Boarding fee', amount: 12000 }],
  forecast: { weekday: 600, weekend: 800, source: 'DEFAULT', historyDays: 5 },
  smoothingFactor: 0.3,
  shortage: null,
};

function server(flow: CashFlow = overview) {
  const saved: unknown[] = [];
  mockFetch((url, init) => {
    if (url.includes('/settings')) {
      if (init?.method === 'PUT') saved.push(JSON.parse(String(init.body)));
      return [200, { buffer: 1000, smoothingFactor: 0.3, goals: [{ id: 'g1', name: 'Laptop', saved: 5000, reserved: true }] }];
    }
    return [200, url.includes('/cash-flow') ? flow : flow.safeToSpend];
  });
  return saved;
}

describe('safe to spend', () => {
  it('joins both lines on today and puts bills on their day', () => {
    const points = chartPoints(overview);
    expect(points.map((p) => [p.actual, p.projected])).toEqual([[26000, undefined], [25000, 25000], [undefined, 12400], [undefined, 11800]]);
    expect(points[2].bills).toEqual([{ name: 'Boarding fee', amount: 12000 }]);
  });

  it('explains the period', () => {
    expect(untilIncome(limit)).toBe('10 days until Salary on 31 Dec');
    expect(untilIncome({ ...limit, assumed: true, days: 1 })).toContain('No income date is known');
  });

  it('shows the limit, its parts and the shortage warning', async () => {
    server({ ...overview, shortage: { date: '2026-12-29', shortBy: 1500, dailyLimit: 420 } });
    renderWithProviders(<SafeToSpendPage />);
    expect(await screen.findByRole('alert')).toHaveTextContent(/You will be Rs\. 1,500(\.00)? short on 29 Dec/);
    expect(screen.getByRole('alert')).toHaveTextContent(/at most Rs\. 420/);
    expect(screen.getByText('Bills before your next income')).toBeInTheDocument();
    expect(screen.getByText(/Boarding fee Rs\. 12,000/)).toBeInTheDocument();
  });

  it('saves the buffer and takes a goal out of the reservation', async () => {
    const saved = server();
    renderWithProviders(<SafeToSpendPage />);
    const buffer = await screen.findByLabelText(/Safety buffer/);
    await userEvent.clear(buffer);
    await userEvent.type(buffer, '2500');
    await userEvent.click(screen.getByRole('switch', { name: /Laptop/ }));
    await userEvent.click(screen.getByRole('button', { name: 'Save' }));
    await waitFor(() => expect(saved).toEqual([{ buffer: 2500, smoothingFactor: 0.3, excludedGoals: ['g1'] }]));
  });

  it('shows the new limit after an expense, but not after income', async () => {
    server();
    renderWithProviders(<ExpenseNotice><p>app</p></ExpenseNotice>);
    act(() => { announceExpense({ type: 'INCOME' } as Transaction); });
    expect(fetch).not.toHaveBeenCalled();
    act(() => { announceExpense({ type: 'EXPENSE' } as Transaction); });
    expect(await screen.findByText(/Safe to spend: Rs\. 700/)).toBeInTheDocument();
  });
});
