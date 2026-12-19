import { formatDate } from '@/lib/format';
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

/** "12 days until Salary on 1 Jan" */
export function untilIncome(s: SafeToSpend): string {
  const days = `${s.days} day${s.days === 1 ? '' : 's'}`;
  if (s.assumed) return `No income date is known, so the next ${days} are planned`;
  return `${days} until ${s.nextIncomeName ?? 'your next income'} on ${shortDate(s.nextIncome)}`;
}
