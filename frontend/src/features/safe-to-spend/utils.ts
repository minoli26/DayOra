import { formatDate, formatLKR } from '@/lib/format';
import type { CashFlow, SafeToSpend } from './api';

export interface ChartPoint {
  date: string;
  actual?: number;
  projected?: number;
  /** Names of the bills due on this day. */
  bills: { name: string; amount: number }[];
}

/** One row per day. Today belongs to both lines, so the projection starts where the actual line ends. */
export function chartPoints({ actual, projected, bills }: Pick<CashFlow, 'actual' | 'projected' | 'bills'>): ChartPoint[] {
  const days = new Map<string, ChartPoint>();
  const point = (date: string) => {
    const p = days.get(date) ?? { date, bills: [] };
    days.set(date, p);
    return p;
  };
  actual.forEach((d) => { point(d.date).actual = Number(d.balance); });
  projected.forEach((d) => { point(d.date).projected = Number(d.balance); });
  const last = actual[actual.length - 1];
  if (last && point(last.date).projected === undefined) point(last.date).projected = Number(last.balance);
  bills.forEach((b) => { days.get(b.date)?.bills.push({ name: b.name, amount: Number(b.amount) }); });
  return [...days.values()].sort((a, b) => a.date.localeCompare(b.date));
}

export const shortDate = (iso: string) => formatDate(iso, { day: 'numeric', month: 'short' });

/** What to do about a shortage; blames the bills only when there are bills. */
export function shortageAdvice({ shortage, safeToSpend: s }: Pick<CashFlow, 'shortage' | 'safeToSpend'>): string {
  if (shortage && Number(shortage.dailyLimit) > 0) return `Spend at most ${formatLKR(shortage.dailyLimit, { whole: true })} a day to avoid it.`;
  if (Number(s.balance) < 0) return 'Your wallets are already below zero. Add your income or correct a wallet balance to fix this.';
  if (Number(s.fixedPayments) > 0) return 'Your bills alone cost more than you have. Move a bill or add money before that day.';
  return 'Your usual spending is more than you have left. Spend only on what you need, or add money before that day.';
}

/** "12 days until Salary on 1 Jan" */
export function untilIncome(s: SafeToSpend): string {
  const days = `${s.days} day${s.days === 1 ? '' : 's'}`;
  if (s.assumed) return `No income date is known, so the next ${days} are planned`;
  return `${days} until ${s.nextIncomeName ?? 'your next income'} on ${shortDate(s.nextIncome)}`;
}
