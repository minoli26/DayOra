import type { TimelineItem } from './api';

export type ItemState = 'done' | 'past' | 'current' | 'next' | 'later';

/**
 * Where each timed item stands right now. Items running now are 'current'; when nothing is running, the first one
 * still to come is 'next'.
 */
export function timelineStates(items: TimelineItem[], now: number): Map<string, ItemState> {
  const out = new Map<string, ItemState>();
  for (const t of items) {
    const start = new Date(t.item.start).getTime();
    const end = new Date(t.item.end).getTime();
    out.set(t.item.id, t.done ? 'done' : t.item.allDay ? 'later' : now >= start && now < end ? 'current' : now >= end ? 'past' : 'later');
  }
  if (![...out.values()].includes('current')) {
    const next = items.find((t) => !t.item.allDay && out.get(t.item.id) === 'later');
    if (next) out.set(next.item.id, 'next');
  }
  return out;
}

/** Share of a running item that is over, 0-100. */
export function progressOf(start: string, end: string, now: number): number {
  const s = new Date(start).getTime();
  const e = new Date(end).getTime();
  return e <= s ? 0 : Math.round(Math.max(0, Math.min(1, (now - s) / (e - s))) * 100);
}

/** "35 min left" / "1 h 5 min left". */
export function timeLeft(end: string, now: number): string {
  const m = Math.max(0, Math.ceil((new Date(end).getTime() - now) / 60_000));
  return m >= 60 ? `${Math.floor(m / 60)} h${m % 60 ? ` ${m % 60} min` : ''} left` : `${m} min left`;
}
