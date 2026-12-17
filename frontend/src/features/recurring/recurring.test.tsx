import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { renderWithProviders, mockFetch } from '@/test/utils';
import { dueLabel, ordinal, scheduleLabel, statusTone } from './utils';
import { SettleModal } from './components/SettleModal';
import type { Bill } from './api';

const bill: Bill = {
  id: 'b1', recurringId: 'r1', name: 'Electricity', direction: 'EXPENSE', amountType: 'ESTIMATED', dueDate: '2026-12-01',
  amount: 2500, displayStatus: 'PENDING', overdue: false, daysUntilDue: 3, transactionId: null, categoryIcon: 'zap', categoryColor: '#6366f1',
};

describe('recurring feature', () => {
  it('describes schedules', () => {
    expect(ordinal(1)).toBe('1st');
    expect(ordinal(22)).toBe('22nd');
    expect(ordinal(13)).toBe('13th');
    expect(scheduleLabel({ frequency: 'MONTHLY', dueDay: 5, dueMonth: null })).toBe('Every month on the 5th');
    expect(scheduleLabel({ frequency: 'WEEKLY', dueDay: 7, dueMonth: null })).toBe('Every Sunday');
    expect(scheduleLabel({ frequency: 'YEARLY', dueDay: 28, dueMonth: 2 })).toBe('Every year on 28 Feb');
  });

  it('labels due dates and statuses', () => {
    expect(dueLabel({ daysUntilDue: 0, direction: 'EXPENSE' })).toBe('Due today');
    expect(dueLabel({ daysUntilDue: 3, direction: 'EXPENSE' })).toBe('Due in 3 days');
    expect(dueLabel({ daysUntilDue: -2, direction: 'EXPENSE' })).toBe('2 days overdue');
    expect(dueLabel({ daysUntilDue: 1, direction: 'INCOME' })).toBe('Expected tomorrow');
    expect(statusTone('OVERDUE')).toBe('danger');
    expect(statusTone('RECEIVED')).toBe('success');
  });

  it('marks an estimated bill paid with the real amount', async () => {
    const spy = mockFetch(() => [200, { ...bill, displayStatus: 'PAID' }]);
    const onClose = vi.fn();
    renderWithProviders(<SettleModal bill={bill} onClose={onClose} />);
    expect(screen.getByText('Enter the real amount on the bill')).toBeInTheDocument();
    const amount = screen.getByLabelText('Amount paid (Rs.)');
    await userEvent.clear(amount);
    await userEvent.type(amount, '2730');
    await userEvent.click(screen.getByRole('button', { name: 'Mark paid' }));
    await waitFor(() => expect(onClose).toHaveBeenCalled());
    const [url, init] = spy.mock.calls[0];
    expect(String(url)).toContain('/api/bills/b1/settle');
    expect(JSON.parse(String((init as RequestInit).body)).amount).toBe(2730);
  });
});
