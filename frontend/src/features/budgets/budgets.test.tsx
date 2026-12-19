import { screen } from '@testing-library/react';
import { renderWithProviders } from '@/test/utils';
import { budgetTone, daysLeft } from './utils';
import { BudgetCard } from './components/BudgetCard';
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
});
