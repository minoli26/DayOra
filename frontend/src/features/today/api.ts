import { api } from '@/lib/api';
import type { CalendarItem, SourceType } from '@/features/calendar/api';

export interface TimelineItem {
  item: CalendarItem;
  done: boolean;
  completable: boolean;
  timer: boolean;
}

/** A task, deadline, exam or bill that is still open. */
export interface Commitment {
  id: string;
  type: SourceType;
  title: string;
  subtitle: string | null;
  color: string | null;
  dueAt: string | null;
  timed: boolean;
  importance: number;
  importanceLabel: string;
  cost: number | null;
  link: string;
}

export interface Priority {
  item: Commitment;
  score: number;
  pinned: boolean;
  overdue: boolean;
  reason: string;
}

export interface UpcomingItem {
  item: Commitment;
  date: string;
  overdue: boolean;
  when: string;
}

export type SmartTone = 'NEUTRAL' | 'GOOD' | 'WARNING' | 'DANGER';

/** A card from a smart feature (insights, safe-to-spend...). `reason` says why the user sees it. */
export interface SmartCard {
  id: string;
  title: string;
  value: string | null;
  reason: string;
  tone: SmartTone;
  link: string;
}

export interface Today {
  date: string;
  timeline: TimelineItem[];
  priorities: Priority[];
  upcoming: { days: number; totalToPay: number; items: UpcomingItem[] };
  smart: SmartCard[];
}

export const todayApi = {
  get: () => api<Today>('/api/today'),
  complete: (itemId: string, done: boolean) =>
    api<void>('/api/today/complete', { method: 'POST', body: { itemId, done } }),
  candidates: () => api<Priority[]>('/api/today/priorities/candidates'),
  pin: (itemId: string, pinned: boolean) => api<void>('/api/today/pins', { method: 'POST', body: { itemId, pinned } }),
};
