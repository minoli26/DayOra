import { isoDate } from '@/lib/format';

export type PeriodKey = 'this-month' | 'last-month' | 'last-3-months' | 'last-6-months' | 'custom';

/** Date range for a preset period (inclusive). */
export function periodRange(key: PeriodKey, today: Date = new Date(), custom?: { from: string; to: string }): { from: string; to: string } {
  const y = today.getFullYear();
  const m = today.getMonth();
  switch (key) {
    case 'this-month':
      return { from: isoDate(new Date(y, m, 1)), to: isoDate(today) };
    case 'last-month':
      return { from: isoDate(new Date(y, m - 1, 1)), to: isoDate(new Date(y, m, 0)) };
    case 'last-3-months':
      return { from: isoDate(new Date(y, m - 2, 1)), to: isoDate(today) };
    case 'last-6-months':
      return { from: isoDate(new Date(y, m - 5, 1)), to: isoDate(today) };
    case 'custom':
      return custom ?? { from: isoDate(new Date(y, m, 1)), to: isoDate(today) };
  }
}

/** Daily points for ranges up to ~2 months, monthly otherwise. */
export function granularityFor(from: string, to: string): 'DAY' | 'MONTH' {
  const days = (new Date(to).getTime() - new Date(from).getTime()) / 86_400_000;
  return days <= 62 ? 'DAY' : 'MONTH';
}

/** 0..1 intensity -> CSS colour on the brand scale (5 steps, empty cells stay neutral). */
export function heatColor(amount: number, max: number): string {
  if (!amount || max <= 0) return 'rgb(var(--surface-2))';
  const t = Math.min(1, amount / max);
  const steps = [0.18, 0.35, 0.55, 0.75, 1];
  const alpha = steps.find((s) => t <= s) ?? 1;
  return `rgb(var(--brand) / ${alpha})`;
}

export const WEEKDAYS = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'];

/** "1,200" -> compact axis label "1.2k". */
export function compactRs(v: number): string {
  if (Math.abs(v) >= 1_000_000) return `${(v / 1_000_000).toFixed(1)}M`;
  if (Math.abs(v) >= 1000) return `${(v / 1000).toFixed(v >= 10_000 ? 0 : 1)}k`;
  return String(Math.round(v));
}
