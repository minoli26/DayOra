import { screen } from '@testing-library/react';
import { renderWithProviders } from '@/test/utils';
import { GoalCard } from './components/GoalCard';
import type { Goal } from './api';

const goal = (patch: Partial<Goal> = {}): Goal => ({
  id: 'g', name: 'Laptop fund', targetAmount: 150000, startDate: '2026-09-01', deadline: '2027-03-01', saved: 60000,
  remaining: 90000, percent: 40, monthsLeft: 4, requiredPerMonth: 22500, expectedByNow: 72928, status: 'BEHIND',
  imageUrl: null, achievedAt: null, ...patch,
});

describe('savings goals', () => {
  it('shows progress, required monthly amount and behind status', () => {
    renderWithProviders(<GoalCard goal={goal()} />);
    expect(screen.getByText('Behind')).toBeInTheDocument();
    expect(screen.getByText('Rs. 22,500')).toBeInTheDocument();
    expect(screen.getByText(/for 4 months/)).toBeInTheDocument();
    expect(screen.getByText(/Rs. 72,928 by now/)).toBeInTheDocument();
    expect(screen.getByRole('progressbar')).toHaveAttribute('aria-valuenow', '40');
  });

  it('achieved goals hide the monthly target', () => {
    renderWithProviders(<GoalCard goal={goal({ status: 'ACHIEVED', saved: 150000, percent: 100, remaining: 0 })} />);
    expect(screen.getByText('Achieved')).toBeInTheDocument();
    expect(screen.queryByText(/per month/)).not.toBeInTheDocument();
  });
});
