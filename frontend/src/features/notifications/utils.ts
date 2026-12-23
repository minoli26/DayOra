import type { QueryClient } from '@tanstack/react-query';
import { formatTime, isoDate } from '@/lib/format';
import type { Alarm, AppNotification } from './api';

export const DAY_LABELS = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'];

/** "Every day", "Weekdays", "Mon, Wed" or "Once". */
export function repeatLabel(days: number[]): string {
  const key = [...days].sort().join('');
  if (key === '') return 'Once';
  if (key === '1234567') return 'Every day';
  if (key === '12345') return 'Weekdays';
  if (key === '67') return 'Weekends';
  return [...days].sort().map((d) => DAY_LABELS[d - 1]).join(', ');
}

export const REMINDER_OFFSETS = [
  { minutes: 0, label: 'At the time' },
  { minutes: 10, label: '10 minutes before' },
  { minutes: 30, label: '30 minutes before' },
  { minutes: 60, label: '1 hour before' },
  { minutes: 180, label: '3 hours before' },
  { minutes: 1440, label: '1 day before' },
  { minutes: 4320, label: '3 days before' },
  { minutes: 10080, label: '1 week before' },
];

/** An alarm should ring up to this long after its time, e.g. when the tab wakes from sleep. */
export const RING_WINDOW_MS = 60_000;

/** The moment an alarm is due right now, or null. */
export function dueAt(alarm: Alarm, now: number): string | null {
  for (const at of [alarm.snoozedUntil, alarm.enabled ? alarm.nextAt : null]) {
    if (!at) continue;
    const late = now - new Date(at).getTime();
    if (late >= 0 && late < RING_WINDOW_MS) return at;
  }
  return null;
}

/** "in 7 h 30 min". */
export function untilLabel(at: string, now: number): string {
  const minutes = Math.max(0, Math.ceil((new Date(at).getTime() - now) / 60_000));
  const d = Math.floor(minutes / 1440);
  const h = Math.floor((minutes % 1440) / 60);
  const m = minutes % 60;
  if (d) return `in ${d} d${h ? ` ${h} h` : ''}`;
  if (h) return `in ${h} h${m ? ` ${m} min` : ''}`;
  return m ? `in ${m} min` : 'now';
}

/** "Just now", "12 min ago", "3 h ago", then the time of day. */
export function agoLabel(at: string, now = Date.now()): string {
  const minutes = Math.floor((now - new Date(at).getTime()) / 60_000);
  if (minutes < 1) return 'Just now';
  if (minutes < 60) return `${minutes} min ago`;
  if (minutes < 360) return `${Math.floor(minutes / 60)} h ago`;
  return formatTime(at);
}

/** Notifications under "Today", "Yesterday" and "Earlier"; empty groups are left out. */
export function groupByAge(list: AppNotification[], today = new Date()): { label: string; items: AppNotification[] }[] {
  const yesterday = new Date(today);
  yesterday.setDate(today.getDate() - 1);
  const label = (n: AppNotification) => {
    const day = isoDate(new Date(n.createdAt));
    return day >= isoDate(today) ? 'Today' : day === isoDate(yesterday) ? 'Yesterday' : 'Earlier';
  };
  return ['Today', 'Yesterday', 'Earlier'].map((l) => ({ label: l, items: list.filter((n) => label(n) === l) })).filter((g) => g.items.length > 0);
}

/** Queries to refresh for each live update type (E19-07). Only queries on screen are fetched again. */
const REFRESH: Record<string, string[]> = {
  NOTIFICATION: ['notifications', 'alarms', 'reminders'],
  CALENDAR: ['calendar', 'today', 'reminders'],
  FINANCE: ['transactions', 'wallets', 'budgets', 'bills', 'reports', 'goals', 'today', 'safe-to-spend'],
  INSIGHT: ['insights', 'today'],
  SAFE_TO_SPEND: ['safe-to-spend', 'today'],
};

export function applyLiveUpdate(qc: QueryClient, type: string) {
  (REFRESH[type] ?? []).forEach((key) => void qc.invalidateQueries({ queryKey: [key] }));
}

/** One line in the inbox: the newest alert, plus older alerts about the same budget folded under it. */
export interface InboxEntry {
  n: AppNotification;
  older: AppNotification[];
}

/**
 * A budget sends up to three alerts (50%, 80%, over). The inbox shows only the newest one per budget, so
 * "Food budget exceeded" is one line instead of three. The list arrives newest first.
 */
export function foldBudgetAlerts(items: AppNotification[]): InboxEntry[] {
  const out: InboxEntry[] = [];
  const byBudget = new Map<string, InboxEntry>();
  for (const n of items) {
    const budget = n.type === 'BUDGET_ALERT' ? /^(.+?) budget\b/i.exec(n.title)?.[1] : undefined;
    const seen = budget ? byBudget.get(budget) : undefined;
    if (seen) { seen.older.push(n); continue; }
    const entry = { n, older: [] };
    if (budget) byBudget.set(budget, entry);
    out.push(entry);
  }
  return out;
}
