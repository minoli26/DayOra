import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { mockFetch, renderWithProviders } from '@/test/utils';
import { modules } from '@/app/registry';
import { DashboardPage } from '@/pages/DashboardPage';
import type { CalendarItem } from '@/features/calendar/api';
import type { Priority, TimelineItem, Today, UpcomingItem } from './api';
import { dayFacts, progressOf, timeLeft, timelineStates } from './utils';
import { TimelineWidget } from './widgets/TimelineWidget';
import { PrioritiesWidget } from './widgets/PrioritiesWidget';
import { UpcomingWidget } from './widgets/UpcomingWidget';
import { SmartWidget } from './widgets/SmartWidget';

const minutes = (m: number) => new Date(Date.now() + m * 60_000).toISOString();

function entry(id: string, title: string, start: string, end: string, extra: Partial<TimelineItem> = {}, type: CalendarItem['sourceType'] = 'WORK_TASK'): TimelineItem {
  return {
    item: {
      id: `${type}:${id}`, sourceType: type, sourceId: id, title, start, end, allDay: false, category: 'WORK', color: null, fixed: false,
      recurring: false, movable: true, blocking: true, location: null, link: null, moduleId: null, detail: null,
    },
    done: false, completable: true, timer: true, ...extra,
  };
}

const commitment = (id: string, title: string) => ({
  id, type: 'WORK_TASK' as const, title, subtitle: null, color: null, dueAt: minutes(600), timed: true, importance: 0.8,
  importanceLabel: 'High priority', cost: null, link: '/tasks',
});

function today(over: Partial<Today> = {}): Today {
  return {
    date: '2026-12-21',
    timeline: [
      entry('a', 'Standup', minutes(-120), minutes(-90)),
      entry('b', 'Write report', minutes(-30), minutes(30)),
      entry('c', 'Gym', minutes(120), minutes(180), { timer: false }, 'PERSONAL_TASK'),
    ],
    priorities: [{ item: commitment('WORK_TASK:b', 'Write report'), score: 90, pinned: false, overdue: false, reason: 'Due today · High priority' }],
    upcoming: {
      days: 7, totalToPay: 12000, items: [
        { item: commitment('WORK_TASK:x', 'Old task'), date: '2026-12-18', overdue: true, when: 'Overdue since Fri 18 Dec' },
        { item: { ...commitment('BILL:b1', 'Boarding fee'), type: 'BILL', cost: 12000, link: '/bills' }, date: '2026-12-24', overdue: false, when: 'Due in 3 days' },
      ],
    },
    smart: [],
    ...over,
  };
}

describe('timeline', () => {
  it('knows what is running, over and next', () => {
    const now = Date.now();
    const list = today().timeline;
    const states = timelineStates(list, now);
    expect([...states.values()]).toEqual(['past', 'current', 'later']);
    // nothing running: the first one still to come is "next"
    expect(timelineStates([list[0], list[2]], now).get('PERSONAL_TASK:c')).toBe('next');
    expect(progressOf(minutes(-30), minutes(30), now)).toBe(50);
    expect(timeLeft(new Date(now + 65 * 60_000).toISOString(), now)).toBe('1 h 5 min left');
  });

  it('highlights the current item, ticks off with undo and starts a timer', async () => {
    const calls: { url: string; body: unknown }[] = [];
    mockFetch((url, init) => {
      if (init?.method === 'POST') calls.push({ url, body: JSON.parse(String(init.body)) });
      if (url.includes('/running')) return [204, undefined];
      if (init?.method === 'POST') return url.includes('time-entries') ? [201, { id: 't' }] : [204, undefined];
      return [200, today()];
    });
    renderWithProviders(<TimelineWidget />);
    const rows = await within(await screen.findByRole('list', { name: 'Timeline' })).findAllByRole('listitem');
    expect(rows.map((r) => r.getAttribute('aria-current'))).toEqual([null, 'time', null]);
    expect(within(rows[1]).getByText('Now')).toBeInTheDocument();

    await userEvent.click(screen.getByRole('button', { name: 'Start timer for "Write report"' }));
    await waitFor(() => expect(calls[0]).toMatchObject({ body: { taskId: 'b' } }));
    await userEvent.click(screen.getByRole('button', { name: 'Mark "Write report" as done' }));
    expect(await screen.findByRole('status')).toHaveTextContent('"Write report" is done.');
    await userEvent.click(screen.getByRole('button', { name: 'Undo' }));
    await waitFor(() => expect(calls[2].body).toEqual({ itemId: 'WORK_TASK:b', done: false }));
  });
});

describe('priorities and upcoming', () => {
  it('shows the reason and pins a task', async () => {
    const fetch = mockFetch((_url, init) => (init?.method === 'POST' ? [204, undefined] : [200, today()]));
    renderWithProviders(<PrioritiesWidget />);
    expect(await screen.findByText('Due today · High priority')).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Pin "Write report"' }));
    await waitFor(() => expect(fetch.mock.calls.some(([u, i]) => String(u).includes('/pins') && String(i?.body).includes('"pinned":true'))).toBe(true));
  });

  it('groups payments and deadlines by day with overdue first', async () => {
    mockFetch(() => [200, today()]);
    renderWithProviders(<UpcomingWidget />);
    const sections = await screen.findAllByRole('region');
    expect(sections[0]).toHaveAccessibleName('Overdue');
    expect(within(sections[1]).getByText('Boarding fee')).toBeInTheDocument();
    expect(screen.getByText('Keep Rs. 12,000 ready for payments.')).toBeInTheDocument();
  });
});

describe('smart cards', () => {
  it('show only the headline and open the page or the insight behind it', async () => {
    mockFetch(() => [200, today({ smart: [{ id: 's', title: 'Safe to spend', value: 'Rs. 850', reason: '12 days until payday', tone: 'GOOD', link: '/safe-to-spend' },
      { id: 'insight-i1', title: '6 deadlines', value: null, reason: 'Start early. Why: Due soon', tone: 'DANGER', link: '/insights' }] })]);
    renderWithProviders(<SmartWidget />);
    expect(await screen.findByRole('link', { name: /Safe to spend.*Rs\. 850/ })).toHaveAttribute('href', '/safe-to-spend');
    expect(screen.getByRole('link', { name: /6 deadlines/ })).toHaveAttribute('href', '/insights?open=i1');
    expect(screen.queryByText(/12 days until payday/)).not.toBeInTheDocument();
  });

  it('the Today page shows the combined widgets instead of the per-area ones', async () => {
    mockFetch((url) => (url.includes('/api/today') ? [200, today()] : [404, { code: 'NOT_FOUND', message: 'x' }]));
    renderWithProviders(<DashboardPage />);
    expect(await screen.findByRole('heading', { name: 'Next 7 days' })).toBeInTheDocument();
    expect(screen.queryByRole('heading', { name: 'Upcoming payments' })).not.toBeInTheDocument();
    expect(screen.queryByRole('heading', { name: 'For you' })).not.toBeInTheDocument();
    expect(modules.some((m) => m.id === 'today')).toBe(true);
  });
});

describe('the Today greeting', () => {
  it('sums up the day: what is next, progress, the top priority and what is due', () => {
    const at = (h: number) => `2026-12-24T${String(h).padStart(2, '0')}:00:00`;
    const item = (title: string, start: number, end: number) =>
      ({ id: title, title, start: at(start), end: at(end), allDay: false } as unknown as TimelineItem['item']);
    const facts = dayFacts({
      date: '2026-12-24',
      timeline: [
        { item: item('Breakfast', 7, 8), done: true, completable: true, timer: false },
        { item: item('Lecture', 10, 12), done: false, completable: false, timer: false },
      ],
      priorities: [{ item: { title: 'Send invoice' } as Priority['item'], score: 90, pinned: false, overdue: true, reason: 'due' }],
      upcoming: { days: 7, totalToPay: 0, items: [{ overdue: true } as UpcomingItem, { overdue: false } as UpcomingItem] },
      smart: [],
    }, new Date(at(9)).getTime());
    expect(facts.sentence).toBe('1 of 2 things still to do today, next is Lecture. 1 thing is overdue.');
    expect(facts.next).toBe('Lecture');
    expect(facts.done).toBe(1);
    expect(facts.top).toBe('Send invoice');
    expect(facts.topWhy).toBe('overdue');
    expect(facts.dueSoon).toBe(1);
  });
});
