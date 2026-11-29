import type { Budget } from './api';

/** Badge tone for a budget: amber from 80 %, red from 100 % (E03-02). */
export function budgetTone(percentUsed: number): 'brand' | 'warning' | 'danger' {
  if (percentUsed >= 100) return 'danger';
  if (percentUsed >= 80) return 'warning';
  return 'brand';
}

export function budgetHeadline(b: Pick<Budget, 'remaining' | 'status'>): string {
  return b.remaining >= 0 ? 'left' : 'over budget';
}

/** Days left in the period including today (for a "per day" hint). */
export function daysLeft(periodEnd: string, today: Date = new Date()): number {
  const [y, m, d] = periodEnd.split('-').map(Number);
  const end = new Date(y, m - 1, d);
  const start = new Date(today.getFullYear(), today.getMonth(), today.getDate());
  return Math.max(1, Math.round((end.getTime() - start.getTime()) / 86_400_000) + 1);
}
