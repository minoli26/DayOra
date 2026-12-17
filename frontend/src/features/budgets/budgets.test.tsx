import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { renderWithProviders, mockFetch } from '@/test/utils';
import { budgetTone, daysLeft } from './utils';
import { BudgetCard } from './components/BudgetCard';
import { NotificationBell } from './components/NotificationBell';
import type { Budget } from './api';

const budget: Budget = {
  id: 'b', categoryId: 'food', categoryName: 'Food', categoryIcon: 'utensils', categoryColor: '#f97316',
  period: 'MONTHLY', amount: 5000, rollover: true, active: true, periodStart: '2026-11-01', periodEnd: '2026-11-30',
  carriedOver: 800, available: 5800, spent: 6200, remaining: -400, percentUsed: 106.9, status: 'OVER', alertsSent: [50, 80, 100],
};

describe('budgets feature', () => {
  it('colour changes at 80 and 100 percent', () => {
    expect(budgetTone(79.9)).toBe('brand');
    expect(budgetTone(80)).toBe('warning');
    expect(budgetTone(100)).toBe('danger');
  });

  it('counts days left including today', () => {
    expect(daysLeft('2026-11-30', new Date(2026, 10, 28))).toBe(3);
    expect(daysLeft('2026-11-01', new Date(2026, 10, 28))).toBe(1);
  });

  it('shows spent, over-budget amount, rollover and alerts', () => {
    renderWithProviders(<BudgetCard budget={budget} />);
    expect(screen.getByText('Rs. 6,200')).toBeInTheDocument();
    expect(screen.getByText('Rs. 400 over')).toBeInTheDocument();
    expect(screen.getByText(/rolled over/)).toBeInTheDocument();
    expect(screen.getByText('Alerts sent: 50%, 80%, 100%')).toBeInTheDocument();
    expect(screen.getByRole('progressbar')).toHaveAttribute('aria-valuenow', '107');
  });

  it('notification bell shows unread count and the alert list', async () => {
    mockFetch((url) => {
      if (url.includes('unread-count')) return [200, { count: 2 }];
      return [200, [{ id: 'n', type: 'BUDGET_ALERT', severity: 'CRITICAL', title: 'Food budget exceeded',
        message: 'You have spent Rs. 6,200', link: '/budgets', read: false, createdAt: new Date().toISOString() }]];
    });
    renderWithProviders(<NotificationBell />);
    const bell = await screen.findByRole('button', { name: 'Notifications, 2 unread' });
    await userEvent.click(bell);
    expect(await screen.findByText('Food budget exceeded')).toBeInTheDocument();
  });
});
