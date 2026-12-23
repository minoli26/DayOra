import { fireEvent, screen, waitFor } from '@testing-library/react';
import { mockFetch, renderWithProviders } from '@/test/utils';
import { LifeBalancePage } from './pages/LifeBalancePage';
import type { BalanceOverview, WeekResult } from './api';

afterEach(() => vi.restoreAllMocks());

const inputs = {
  weekStart: '2026-12-21', days: 2, tasksDue: 2, tasksOnTime: 1, lateTasks: ['Lab report'], plannedStudyMinutes: 240,
  studiedMinutes: 120, quizAverage: 70, quizAttempts: 2, lateNights: 1, restDays: 1, habitDone: 1, habitTarget: 2,
};

const week: WeekResult = {
  weekStart: '2026-12-21', until: '2026-12-22', complete: false, score: 64, inputs,
  dimensions: [
    { dimension: 'FINANCIAL', score: 82, parts: [{ name: 'Budgets kept', value: 0.9, weight: 0.6 }] },
    { dimension: 'PRODUCTIVITY', score: 50, parts: [{ name: 'Done on time', value: 0.5, weight: 1 }] },
    { dimension: 'LEARNING', score: 58, parts: [{ name: 'Study vs plan', value: 0.5, weight: 0.6 }] },
    { dimension: 'WELLBEING', score: null, parts: [] },
  ],
};

const overview = (over: Partial<BalanceOverview> = {}): BalanceOverview => ({
  current: week, lastWeek: { ...week, weekStart: '2026-12-14', until: '2026-12-20', complete: true, score: 58 }, change: 6,
  history: [
    { weekStart: '2026-12-07', score: 55, financial: 70, productivity: 40, learning: 50, wellbeing: 60 },
    { weekStart: '2026-12-14', score: 58, financial: 75, productivity: 45, learning: 55, wellbeing: 58 },
  ],
  weights: { financial: 25, productivity: 25, learning: 25, wellbeing: 25 },
  weakest: { dimension: 'PRODUCTIVITY', score: 50, title: 'Finish tasks before they are due', reason: '1 of 2 things due this week were late or are not done: Lab report.', action: 'Split the next big task into small steps.', link: '/workload' },
  ...over,
});

describe('life balance (E26)', () => {
  it('shows the score, the change, each dimension and the weakest area', async () => {
    mockFetch((url) => (url.endsWith('/api/life-balance') ? [200, overview()] : [404, {}]));
    renderWithProviders(<LifeBalancePage />, { route: '/life-balance' });
    const hero = await screen.findByRole('region', { name: 'Life Balance Score' });
    expect(hero).toHaveTextContent('64of 100');
    expect(hero).toHaveTextContent('+6 since the week before');
    expect(hero).toHaveTextContent('This week so far');
    expect(screen.getByRole('article', { name: 'Well-being' })).toHaveTextContent('No data this week yet');
    const weakest = screen.getByRole('region', { name: 'Weakest area' });
    expect(weakest).toHaveTextContent('Finish tasks before they are due');
    expect(weakest).toHaveTextContent('Lab report');
    expect(screen.getByRole('link', { name: /Take a step/ })).toHaveAttribute('href', '/workload');
  });

  it('only saves weights that add up to 100', async () => {
    const calls: unknown[] = [];
    mockFetch((url, init) => {
      if (url.endsWith('/api/life-balance/weights')) {
        const body = JSON.parse(String(init?.body));
        calls.push(body);
        return [200, overview({ weights: body })];
      }
      return url.endsWith('/api/life-balance') ? [200, overview()] : [404, {}];
    });
    renderWithProviders(<LifeBalancePage />, { route: '/life-balance' });
    const save = await screen.findByRole('button', { name: 'Save weights' });
    expect(save).toBeDisabled();

    fireEvent.change(screen.getByLabelText('Learning weight'), { target: { value: '45' } });
    expect(screen.getByRole('status')).toHaveTextContent('Total 120% · remove 20%');
    expect(save).toBeDisabled();

    fireEvent.click(screen.getByRole('button', { name: 'Exam season' }));
    expect(screen.getByRole('status')).toHaveTextContent('Total 100%');
    fireEvent.click(save);
    await waitFor(() => expect(calls).toEqual([{ financial: 15, productivity: 25, learning: 40, wellbeing: 20 }]));
  });

  it('explains when there is no score yet', async () => {
    mockFetch((url) => (url.endsWith('/api/life-balance')
      ? [200, overview({ current: null, lastWeek: null, change: null, history: [], weakest: null })] : [404, {}]));
    renderWithProviders(<LifeBalancePage />, { route: '/life-balance' });
    expect(await screen.findByText('Your first score appears tomorrow')).toBeInTheDocument();
    expect(screen.getByText('Your history starts soon')).toBeInTheDocument();
  });
});
