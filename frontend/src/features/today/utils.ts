import { formatTime } from '@/lib/format';
import type { Today, TimelineItem } from './api';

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

/** What the greeting says: the next thing, progress through the day, the top priority and what is due. */
export function dayFacts(t: Today, now: number) {
  const timed = t.timeline.filter((x) => !x.item.allDay);
  const next = timed.find((x) => !x.done && new Date(x.item.end).getTime() > now);
  const running = next && new Date(next.item.start).getTime() <= now;
  const done = t.timeline.filter((x) => x.done).length;
  const total = t.timeline.length;
  const left = total - done;
  const overdue = t.upcoming.items.filter((u) => u.overdue).length;
  const dueSoon = t.upcoming.items.length - overdue;
  const top = t.priorities[0];
  const sentence = total === 0
    ? 'Nothing is planned for today. A good day to get ahead.'
    : left === 0
      ? `All ${total} things on today's list are done. Nice work!`
      : `${left} of ${total} things still to do today${next ? `, next is ${next.item.title}` : ''}.${overdue ? ` ${overdue} ${overdue === 1 ? 'thing is' : 'things are'} overdue.` : ''}`;
  return {
    sentence,
    next: next?.item.title ?? null,
    nextWhen: next ? (running ? `now, until ${formatTime(next.item.end)}` : `at ${formatTime(next.item.start)}`) : undefined,
    done,
    total,
    top: top?.item.title ?? null,
    topWhy: top ? (top.overdue ? 'overdue' : top.reason) : undefined,
    overdue,
    dueSoon,
  };
}
