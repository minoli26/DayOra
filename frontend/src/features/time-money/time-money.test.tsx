import { fireEvent, screen, waitFor } from '@testing-library/react';
import { mockFetch, renderWithProviders } from '@/test/utils';
import { TimeMoneyPage } from './pages/TimeMoneyPage';
import type { TimeMoneyOverview } from './api';

afterEach(() => vi.restoreAllMocks());

const day = (date: string, busyness: number) => ({
  date, busyness, parts: { scheduled: 0.5, work: 0.25, deadlines: 0.5, late: 0, score: busyness },
  load: { date, scheduledMinutes: 240, shiftMinutes: 120, deadlinesToday: 1, deadlinesSoon: 0, lateMinutes: 0 },
});

const overview = (over: Partial<TimeMoneyOverview> = {}): TimeMoneyOverview => ({
  today: day('2026-12-23', 38),
  nextDays: [day('2026-12-23', 38), day('2026-12-24', 72)],
  weeks: [
    { weekStart: '2026-12-07', busyness: 30, spending: 7200, predicted: 7300, future: false, heavy: false },
    { weekStart: '2027-01-04', busyness: 70, spending: null, predicted: 9100, future: true, heavy: true },
  ],
  correlations: [
    { categoryId: 'c1', category: 'Dinner-out', parent: 'Food', result: { r: 0.46, p: 0.0004, days: 110, spendingDays: 30, usable: true, strength: 'MODERATE' }, busyDayAverage: 520, calmDayAverage: 140 },
    { categoryId: 'c2', category: 'Shopping', parent: null, result: { r: 0.05, p: 0.6, days: 110, spendingDays: 14, usable: false, strength: 'NONE' }, busyDayAverage: 300, calmDayAverage: 290 },
  ],
  model: { intercept: 5200, perPoint: 55.4, r2: 0.41, weeks: 15, evaluation: { trainWeeks: 11, testWeeks: 4, mae: 820, baselineMae: 1400, beatsBaseline: true } },
  heavyWeek: null, historyDays: 120, busyDayThreshold: 50,
  ...over,
});

const heavy = {
  warning: { weekStart: '2027-01-04', busyness: 70, usualBusyness: 35, threshold: 55, similarSpending: 9400, otherSpending: 7400, extra: 2000, reserve: 2000, similarWeeks: 3, predicted: 9100 },
  weekEnd: '2027-01-10', tips: ['Prepare meals before the week starts.', 'Put Rs. 2,000 aside now.'], reserveGoalId: null, reserved: null,
};

describe('time and money (E25)', () => {
  it('says in plain words what a busy day costs, then the details behind it', async () => {
    mockFetch((url) => (url.endsWith('/api/time-money') ? [200, overview()] : [404, {}]));
    renderWithProviders(<TimeMoneyPage />, { route: '/time-money' });
    const summary = await screen.findByRole('region', { name: 'Time and money summary' });
    expect(summary).toHaveTextContent(/On busy days you spend about Rs\.?\s?380(\.00)? more/);
    expect(summary).toHaveTextContent('Mostly on Dinner-out.');
    expect(screen.getByLabelText('Busyness')).toHaveTextContent('38of 100');
    expect(screen.getByLabelText('Busyness')).toHaveTextContent('4 h planned · 2 h of work · 1 deadline today');
    expect(screen.getByText(/on busy days$/)).toHaveTextContent(/\+Rs\.?\s?380/);
    // the statistics stay on the page, in the section that opens on request
    expect(screen.getByText('The numbers behind this')).toBeInTheDocument();
    expect(screen.getByText(/Clear link · r = 0.46/)).toBeInTheDocument();
    expect(screen.getByText('Not enough evidence')).toBeInTheDocument();
    expect(screen.getByText('Better than the average')).toBeInTheDocument();
    expect(screen.getByLabelText('Busyness of the next 14 days')).toHaveTextContent('72');
  });

  it('warns before a heavy week and reserves the suggested amount in one tap', async () => {
    let reserved: unknown;
    mockFetch((url, init) => {
      if (url.endsWith('/api/time-money/reserve')) { reserved = JSON.parse(String(init?.body)); return [200, { goalId: 'g', goalName: 'Busy week buffer', amount: 2000, reserved: 2000 }]; }
      return [200, overview({ heavyWeek: heavy })];
    });
    renderWithProviders(<TimeMoneyPage />, { route: '/time-money' });
    const banner = await screen.findByRole('region', { name: 'Heavy week ahead' });
    expect(banner).toHaveTextContent(/In similar weeks you spent Rs\.?\s?2,000(\.00)? more/);
    expect(banner).toHaveTextContent('Prepare meals before the week starts.');
    fireEvent.click(screen.getByRole('button', { name: /Reserve Rs/ }));
    await waitFor(() => expect(reserved).toEqual({ weekStart: '2027-01-04' }));
  });

  it('explains when there is not enough data', async () => {
    mockFetch((url) => (url.endsWith('/api/time-money') ? [200, overview({ correlations: [], model: null })] : [404, {}]));
    renderWithProviders(<TimeMoneyPage />, { route: '/time-money' });
    expect(await screen.findByText('No clear link yet')).toBeInTheDocument();
    expect(screen.getAllByText('Not enough data yet')).toHaveLength(2);
    expect(screen.getByText('Needs six complete weeks')).toBeInTheDocument();
  });
});
