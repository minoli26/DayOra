import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { renderWithProviders, mockFetch } from '@/test/utils';
import { isoDate } from '@/lib/format';
import { elapsed, hoursText, mondayOf, type Workload } from './api';
import { SchedulePage } from './pages/SchedulePage';
import { TimePage } from './pages/TimePage';
import { WorkloadPage } from './pages/WorkloadPage';

afterEach(() => vi.restoreAllMocks());

const at = (dayOffset: number, hour: number) => {
  const d = mondayOf(new Date());
  d.setDate(d.getDate() + dayOffset);
  d.setHours(hour, 0, 0, 0);
  return d.toISOString();
};

describe('work time', () => {
  it('formats hours and timers and finds Monday', () => {
    expect(hoursText(45)).toBe('45m');
    expect(hoursText(120)).toBe('2h');
    expect(hoursText(135)).toBe('2h 15m');
    expect(elapsed('2026-12-14T09:00:00Z', new Date('2026-12-14T10:02:05Z').getTime())).toBe('1:02:05');
    expect(isoDate(mondayOf(new Date(2026, 11, 20)))).toBe('2026-12-14');
  });

  it('puts meetings and shifts on the right day and opens a meeting to edit', async () => {
    const meeting = { id: 'm1', title: 'Client check-in', startsAt: at(1, 10), endsAt: at(1, 11), location: null, link: 'https://meet.example/abc', notes: null, reminderMinutes: 30, project: null };
    mockFetch((url) => {
      if (url.includes('/api/work-schedule')) return [200, [
        { kind: 'MEETING', id: 'm1', title: 'Client check-in', startsAt: at(1, 10), endsAt: at(1, 11), location: null, link: meeting.link, color: '#6366f1', fixed: false },
        { kind: 'SHIFT', id: 's1', title: 'Café shift', startsAt: at(5, 8), endsAt: at(5, 14), location: 'Campus café', link: null, color: '#d97706', fixed: true },
      ]];
      if (url.includes('/api/meetings')) return [200, [meeting]];
      if (url.includes('/api/shifts')) return [200, [{ id: 's1', title: 'Café shift', days: [6, 7], startTime: '08:00:00', endTime: '14:00:00', fromDate: '2026-09-01', toDate: null, location: 'Campus café', fixed: true, color: '#d97706', minutesPerWeek: 720 }]];
      return [200, []];
    });
    renderWithProviders(<SchedulePage />);
    const tuesday = await screen.findByRole('region', { name: /^Tue/ });
    expect(within(tuesday).getByText('Client check-in')).toBeInTheDocument();
    expect(within(screen.getByRole('region', { name: /^Sat/ })).getByText('Campus café')).toBeInTheDocument();
    expect(await screen.findByText('Sat, Sun 08:00 - 14:00')).toBeInTheDocument();
    expect(screen.getByText('12h / week')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /Join/ })).toHaveAttribute('href', 'https://meet.example/abc');

    await userEvent.click(within(tuesday).getByRole('button', { name: /Client check-in/ }));
    const dialog = await screen.findByRole('dialog');
    expect(within(dialog).getByLabelText('Title')).toHaveValue('Client check-in');
    expect(within(dialog).getByLabelText('Reminder')).toHaveValue('30');
  });

  it('starts the timer for a task and stops a running one', async () => {
    let running: unknown;
    const fetch = mockFetch((url) => {
      if (url.includes('/running')) return running ? [200, running] : [204, null];
      if (url.includes('/start')) { running = { id: 'e1', task: { id: 't1', title: 'Build gallery' }, project: null, description: null, startedAt: new Date().toISOString(), endedAt: null, minutes: 0, running: true, source: 'TIMER' }; return [201, running]; }
      if (url.includes('/stop')) { running = undefined; return [200, {}]; }
      if (url.includes('/api/tasks')) return [200, [{ id: 't1', title: 'Build gallery', status: 'IN_PROGRESS', project: null }]];
      return [200, []];
    });
    renderWithProviders(<TimePage />);
    await waitFor(() => expect(screen.getByRole('option', { name: 'Build gallery' })).toBeInTheDocument());
    await userEvent.selectOptions(screen.getByLabelText('Task'), 't1');
    await userEvent.click(screen.getByRole('button', { name: 'Start' }));
    const post = fetch.mock.calls.find(([u]) => String(u).includes('/start'));
    expect(JSON.parse(String((post![1] as RequestInit).body))).toMatchObject({ taskId: 't1' });
    expect(await screen.findByLabelText('Elapsed time')).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Stop' }));
    await waitFor(() => expect(fetch.mock.calls.some(([u]) => String(u).includes('/stop'))).toBe(true));
  });

  it('warns about an overloaded week and saves a new limit', async () => {
    const zero = { CLASSES: 0, STUDY: 0, WORK: 0, PERSONAL: 0 };
    const w: Workload = {
      weekStart: '2026-12-14', weekEnd: '2026-12-20', limitHours: 40, totalMinutes: 2700, percent: 113, overloaded: true,
      categories: { CLASSES: 900, STUDY: 600, WORK: 1080, PERSONAL: 120 },
      days: Array.from({ length: 7 }, (_, i) => ({ date: `2026-12-${14 + i}`, minutes: { ...zero, WORK: 150 }, totalMinutes: 150 })),
      history: [],
    };
    const fetch = mockFetch((_url, init) => (init?.method === 'PUT' ? [200, { weeklyLimitHours: 50 }] : [200, w]));
    renderWithProviders(<WorkloadPage />);
    expect(await screen.findByRole('alert')).toHaveTextContent('45h planned against your limit of 40 h');
    expect(screen.getByText('18h')).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Change limit' }));
    await userEvent.type(screen.getByLabelText('Weekly limit (hours)'), '200');
    expect(screen.getByText('5 - 120 hours')).toBeInTheDocument();
    await userEvent.clear(screen.getByLabelText('Weekly limit (hours)'));
    await userEvent.type(screen.getByLabelText('Weekly limit (hours)'), '50');
    await userEvent.click(screen.getByRole('button', { name: 'Save limit' }));
    await waitFor(() => {
      const put = fetch.mock.calls.find(([, i]) => (i as RequestInit | undefined)?.method === 'PUT');
      expect(JSON.parse(String((put![1] as RequestInit).body))).toEqual({ weeklyLimitHours: 50 });
    });
  });
});
