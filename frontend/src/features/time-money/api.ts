import { api } from '@/lib/api';

export interface DayLoad { date: string; scheduledMinutes: number; shiftMinutes: number; deadlinesToday: number; deadlinesSoon: number; lateMinutes: number }
export interface BusynessParts { scheduled: number; work: number; deadlines: number; late: number; score: number }
export interface BusyDay { date: string; busyness: number; parts: BusynessParts; load: DayLoad }
export interface WeekPoint { weekStart: string; busyness: number; spending: number | null; predicted: number | null; future: boolean; heavy: boolean }
export interface CorrelationResult { r: number; p: number; days: number; spendingDays: number; usable: boolean; strength: 'NONE' | 'WEAK' | 'MODERATE' | 'STRONG' }
export interface CategoryCorrelation { categoryId: string; category: string; parent: string | null; result: CorrelationResult; busyDayAverage: number | null; calmDayAverage: number | null }
export interface ModelEvaluation { trainWeeks: number; testWeeks: number; mae: number; baselineMae: number; beatsBaseline: boolean }
export interface SpendingModel { intercept: number; perPoint: number; r2: number; weeks: number; evaluation: ModelEvaluation | null }
export interface HeavyWarning {
  weekStart: string; busyness: number; usualBusyness: number; threshold: number; similarSpending: number;
  otherSpending: number; extra: number; reserve: number; similarWeeks: number; predicted: number;
}
export interface HeavyWeek { warning: HeavyWarning; weekEnd: string; tips: string[]; reserveGoalId: string | null; reserved: number | null }
export interface TimeMoneyOverview {
  today: BusyDay; nextDays: BusyDay[]; weeks: WeekPoint[]; correlations: CategoryCorrelation[];
  model: SpendingModel | null; heavyWeek: HeavyWeek | null; historyDays: number; busyDayThreshold: number;
}
export interface ReserveResult { goalId: string; goalName: string; amount: number; reserved: number }

export const timeMoneyKey = ['time-money'] as const;

export const timeMoneyApi = {
  overview: () => api<TimeMoneyOverview>('/api/time-money'),
  reserve: (weekStart: string) => api<ReserveResult>('/api/time-money/reserve', { method: 'POST', body: { weekStart } }),
};

export const busyLevel = (score: number) =>
  score >= 70 ? { label: 'Very busy', tone: 'danger' as const, bar: 'bg-rose-500' }
    : score >= 50 ? { label: 'Busy', tone: 'warning' as const, bar: 'bg-amber-500' }
      : score >= 25 ? { label: 'Normal', tone: 'brand' as const, bar: 'bg-sky-500' }
        : { label: 'Calm', tone: 'success' as const, bar: 'bg-emerald-500' };

export const STRENGTH_LABEL: Record<CorrelationResult['strength'], string> = { NONE: 'No link', WEAK: 'Weak link', MODERATE: 'Clear link', STRONG: 'Strong link' };

/** Categories with a trusted link where a busy day costs more, biggest difference first. */
export const risingOnBusyDays = (items: CategoryCorrelation[]) => items
  .filter((c) => c.result.usable && c.result.r > 0 && c.busyDayAverage != null && c.calmDayAverage != null && c.busyDayAverage > c.calmDayAverage)
  .sort((a, b) => (b.busyDayAverage! - b.calmDayAverage!) - (a.busyDayAverage! - a.calmDayAverage!));

/** Categories with a trusted link where a busy day costs less (e.g. no time to go out). */
export const fallingOnBusyDays = (items: CategoryCorrelation[]) => items
  .filter((c) => c.result.usable && c.result.r < 0 && c.busyDayAverage != null && c.calmDayAverage != null && c.busyDayAverage < c.calmDayAverage);

/** How much more a busy day costs across the trusted categories, and the three that add the most. */
export function extraOnBusyDays(items: CategoryCorrelation[]) {
  const rising = risingOnBusyDays(items);
  const extra = rising.reduce((sum, c) => sum + (c.busyDayAverage! - c.calmDayAverage!), 0);
  return { extra: Math.round(extra), top: rising.slice(0, 3) };
}

const h = (minutes: number) => `${Math.round((minutes / 60) * 10) / 10} h`;

/** Why a day counts as busy, in words. */
export function busyReasons(day: BusyDay): string[] {
  const l = day.load;
  const out: string[] = [];
  if (l.scheduledMinutes > 0) out.push(`${h(l.scheduledMinutes)} planned`);
  if (l.shiftMinutes > 0) out.push(`${h(l.shiftMinutes)} of work`);
  if (l.deadlinesToday > 0) out.push(`${l.deadlinesToday} ${l.deadlinesToday === 1 ? 'deadline' : 'deadlines'} today`);
  else if (l.deadlinesSoon > 0) out.push(`${l.deadlinesSoon} ${l.deadlinesSoon === 1 ? 'deadline' : 'deadlines'} soon`);
  if (l.lateMinutes > 0) out.push('a late night');
  return out;
}
