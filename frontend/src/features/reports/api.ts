import { api, download } from '@/lib/api';
import type { TransactionFilter } from '@/features/transactions/api';

export interface CategorySlice {
  categoryId: string;
  name: string;
  icon: string;
  color: string;
  amount: number;
  percent: number;
  count: number;
}
export interface CategoryReport { from: string; to: string; total: number; slices: CategorySlice[] }

export interface TrendPoint { period: string; label: string; amount: number }
export interface TrendReport {
  from: string; to: string; granularity: 'DAY' | 'MONTH'; points: TrendPoint[]; budgetLine: number | null; average: number;
}

export interface CategoryComparison {
  categoryId: string; name: string; color: string; thisMonth: number; lastMonth: number; change: number;
  changePercent: number | null; threeMonthAverage: number;
}
export interface MonthComparison {
  month: string; previousMonth: string; totalThisMonth: number; totalLastMonth: number; change: number;
  changePercent: number | null; categories: CategoryComparison[];
}

export interface HeatCell { dayOfWeek: number; hour: number; amount: number; count: number }
export interface Heatmap { from: string; to: string; categoryId: string | null; max: number; cells: HeatCell[]; busiestSlot: string | null }

export interface MonthCashflow { month: string; income: number; expense: number; net: number; savingsRate: number }
export interface CashflowReport { months: MonthCashflow[]; totalIncome: number; totalExpense: number; averageSavingsRate: number }

export const reportApi = {
  byCategory: (from: string, to: string) => api<CategoryReport>('/api/reports/by-category', { query: { from, to } }),
  trend: (from: string, to: string, granularity: 'DAY' | 'MONTH') =>
    api<TrendReport>('/api/reports/trend', { query: { from, to, granularity } }),
  monthComparison: (month: string) => api<MonthComparison>('/api/reports/month-comparison', { query: { month } }),
  heatmap: (from: string, to: string, categoryId?: string) =>
    api<Heatmap>('/api/reports/heatmap', { query: { from, to, categoryId } }),
  cashflow: (months: number) => api<CashflowReport>('/api/reports/income-vs-expense', { query: { months } }),
  exportPdf: (from: string, to: string) => download('/api/reports/export/pdf', { from, to }, `dayora-report-${from}-to-${to}.pdf`),
  exportCsv: (filter: TransactionFilter) => download('/api/reports/export/csv', { ...filter }, 'dayora-transactions.csv'),
};
