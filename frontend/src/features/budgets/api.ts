import { api } from '@/lib/api';

export type Period = 'WEEKLY' | 'MONTHLY';
export type BudgetStatus = 'OK' | 'WARNING' | 'OVER';

export interface Budget {
  id: string;
  categoryId: string | null;
  categoryName: string;
  categoryIcon: string;
  categoryColor: string;
  period: Period;
  amount: number;
  rollover: boolean;
  active: boolean;
  periodStart: string;
  periodEnd: string;
  carriedOver: number;
  available: number;
  spent: number;
  remaining: number;
  percentUsed: number;
  status: BudgetStatus;
  alertsSent: number[];
}

export interface BudgetSuggestion {
  categoryId: string | null;
  categoryName: string;
  categoryIcon: string;
  categoryColor: string;
  lastMonths: number[];
  average: number;
  trendPerMonth: number;
  suggestedMonthly: number;
  suggestedWeekly: number;
  explanation: string;
}

export interface AppNotification {
  id: string;
  type: string;
  severity: 'INFO' | 'WARNING' | 'CRITICAL';
  title: string;
  message: string;
  link: string | null;
  read: boolean;
  createdAt: string;
}

export interface BudgetRequest {
  categoryId: string | null;
  period: Period;
  amount: number;
  rollover: boolean;
}

export const budgetApi = {
  list: () => api<Budget[]>('/api/budgets'),
  create: (req: BudgetRequest) => api<Budget>('/api/budgets', { method: 'POST', body: req }),
  update: (id: string, req: { amount?: number; rollover?: boolean; active?: boolean }) =>
    api<Budget>(`/api/budgets/${id}`, { method: 'PATCH', body: req }),
  remove: (id: string) => api<void>(`/api/budgets/${id}`, { method: 'DELETE' }),
  suggestions: () => api<BudgetSuggestion[]>('/api/budgets/suggestions'),

  notifications: (unreadOnly = false) => api<AppNotification[]>('/api/notifications', { query: { unreadOnly, limit: 20 } }),
  unreadCount: () => api<{ count: number }>('/api/notifications/unread-count'),
  markRead: (id: string) => api<void>(`/api/notifications/${id}/read`, { method: 'POST' }),
  markAllRead: () => api<void>('/api/notifications/read-all', { method: 'POST' }),
};
