import { api } from '@/lib/api';
import type { IncomeType } from '@/features/transactions/api';

export type Direction = 'EXPENSE' | 'INCOME';
export type AmountType = 'FIXED' | 'ESTIMATED';
export type Frequency = 'WEEKLY' | 'MONTHLY' | 'YEARLY';

export interface RecurringItem {
  id: string;
  name: string;
  direction: Direction;
  amount: number;
  amountType: AmountType;
  categoryId: string | null;
  categoryName: string | null;
  categoryIcon: string | null;
  categoryColor: string | null;
  incomeType: IncomeType | null;
  walletId: string | null;
  frequency: Frequency;
  dueDay: number;
  dueMonth: number | null;
  startDate: string;
  endDate: string | null;
  reminderOffsets: number[];
  active: boolean;
  nextDueDate: string | null;
}

export interface RecurringRequest {
  name: string;
  direction: Direction;
  amount: number;
  amountType: AmountType;
  categoryId: string | null;
  incomeType: IncomeType | null;
  walletId: string | null;
  frequency: Frequency;
  dueDay: number;
  dueMonth: number | null;
  startDate: string;
  endDate: string | null;
  reminderOffsets: string;
  active: boolean;
}

export interface Bill {
  id: string;
  recurringId: string;
  name: string;
  direction: Direction;
  amountType: AmountType;
  dueDate: string;
  amount: number;
  displayStatus: 'PENDING' | 'OVERDUE' | 'PAID' | 'SKIPPED' | 'EXPECTED' | 'LATE' | 'RECEIVED';
  overdue: boolean;
  daysUntilDue: number;
  transactionId: string | null;
  categoryIcon: string;
  categoryColor: string;
}

export interface Upcoming {
  days: number;
  totalToPay: number;
  totalExpectedIncome: number;
  overdue: Bill[];
  upcoming: Bill[];
}

export interface BillEvent {
  id: string;
  title: string;
  start: string;
  allDay: boolean;
  color: string;
  sourceType: 'BILL' | 'INCOME';
  sourceId: string;
  amount: number;
  status: string;
}

export interface NextIncome {
  date: string | null;
  amount: number | null;
  name: string | null;
  source: 'RECURRING_INCOME' | 'PROFILE_PAYDAY' | 'NONE';
}

export const recurringApi = {
  list: () => api<RecurringItem[]>('/api/recurring'),
  create: (req: RecurringRequest) => api<RecurringItem>('/api/recurring', { method: 'POST', body: req }),
  update: (id: string, req: RecurringRequest) => api<RecurringItem>(`/api/recurring/${id}`, { method: 'PUT', body: req }),
  remove: (id: string) => api<void>(`/api/recurring/${id}`, { method: 'DELETE' }),
  nextIncome: () => api<NextIncome>('/api/recurring/next-income'),
  upcoming: (days = 30) => api<Upcoming>('/api/bills/upcoming', { query: { days } }),
  calendar: (from: string, to: string) => api<BillEvent[]>('/api/bills/calendar', { query: { from, to } }),
  settle: (id: string, req: { amount?: number; walletId?: string | null; date?: string }) =>
    api<Bill>(`/api/bills/${id}/settle`, { method: 'POST', body: req }),
  skip: (id: string) => api<Bill>(`/api/bills/${id}/skip`, { method: 'POST' }),
};
