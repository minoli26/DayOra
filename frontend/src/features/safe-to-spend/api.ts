import { api } from '@/lib/api';

export interface SafeToSpend {
  perDay: number;
  available: number;
  shortfall: number;
  balance: number;
  fixedPayments: number;
  reserved: number;
  savings: number;
  buffer: number;
  days: number;
  nextIncome: string;
  nextIncomeName: string | null;
  /** No income date is known, so a period was assumed. */
  assumed: boolean;
  spentToday: number;
}

export interface DayBalance {
  date: string;
  balance: number;
}

export interface BillMarker {
  date: string;
  name: string;
  amount: number;
}

export interface CashFlow {
  safeToSpend: SafeToSpend;
  actual: DayBalance[];
  projected: DayBalance[];
  bills: BillMarker[];
  forecast: { weekday: number; weekend: number; source: 'HISTORY' | 'DEFAULT'; historyDays: number };
  smoothingFactor: number;
  shortage: { date: string; shortBy: number; dailyLimit: number } | null;
}

export interface CashFlowSettings {
  buffer: number;
  smoothingFactor: number;
  goals: { id: string; name: string; saved: number; reserved: boolean }[];
}

export const cashFlowApi = {
  safeToSpend: () => api<SafeToSpend>('/api/safe-to-spend'),
  overview: () => api<CashFlow>('/api/cash-flow'),
  settings: () => api<CashFlowSettings>('/api/safe-to-spend/settings'),
  save: (req: { buffer: number; smoothingFactor: number; excludedGoals: string[] }) =>
    api<CashFlowSettings>('/api/safe-to-spend/settings', { method: 'PUT', body: req }),
};
