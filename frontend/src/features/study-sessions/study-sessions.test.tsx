import { screen } from '@testing-library/react';
import { renderWithProviders, mockFetch } from '@/test/utils';
import { minutesLabel } from './api';
import { DURATIONS, focusMinutes, mmss, nextPhase, remainingMs, usePomodoro } from './pomodoro';
import { StudyStatsView } from './components/StudyStatsView';
import { LogList } from './components/StudyLists';

afterEach(() => { vi.restoreAllMocks(); usePomodoro.getState().reset(); });

describe('study sessions', () => {
  it('cycles 25/5 with a long break after every fourth focus block', () => {
    expect(nextPhase('focus', 1)).toBe('short');
    expect(nextPhase('focus', 4)).toBe('long');
    expect(nextPhase('short', 1)).toBe('focus');
    expect(nextPhase('long', 4)).toBe('focus');
    expect(DURATIONS.focus).toBe(25 * 60_000);
  });

  it('timer uses timestamps, so pausing keeps the remaining time and counts focus minutes', () => {
    const t0 = 1_000_000;
    usePomodoro.getState().start(t0);
    expect(remainingMs(usePomodoro.getState(), t0 + 60_000)).toBe(24 * 60_000);
    usePomodoro.getState().pause(t0 + 10 * 60_000);
    const s = usePomodoro.getState();
    expect(s.endsAt).toBeNull();
    expect(s.remaining).toBe(15 * 60_000);
    expect(focusMinutes(s)).toBe(10);

    usePomodoro.getState().start(t0 + 20 * 60_000);
    usePomodoro.getState().advance(t0 + 35 * 60_000);   // time is up
    const after = usePomodoro.getState();
    expect(after.completed).toBe(1);
    expect(after.phase).toBe('short');
    expect(focusMinutes(after)).toBe(25);
  });

  it('skipping a focus block early does not count it', () => {
    usePomodoro.getState().start(0);
    usePomodoro.getState().advance(5 * 60_000);
    expect(usePomodoro.getState().completed).toBe(0);
    expect(usePomodoro.getState().phase).toBe('short');
  });

  it('formats time', () => {
    expect(mmss(25 * 60_000)).toBe('25:00');
    expect(mmss(61_500)).toBe('01:02');
    expect(minutesLabel(95)).toBe('1 h 35 min');
    expect(minutesLabel(40)).toBe('40 min');
    expect(minutesLabel(120)).toBe('2 h');
  });

  it('shows statistics', async () => {
    mockFetch(() => [200, { from: '2026-10-26', to: '2026-12-20', plannedMinutes: 600, actualMinutes: 480, completion: 80, sessionsLogged: 9, pomodoros: 12,
      averageFocus: 3.8, streakDays: 4, modules: [{ module: { id: 'm', code: 'IT2030', name: 'DSA', color: '#000' }, plannedMinutes: 600, actualMinutes: 480, completion: 80 }],
      weeks: [{ weekStart: '2026-12-14', plannedMinutes: 600, actualMinutes: 480 }] }]);
    renderWithProviders(<StudyStatsView />);
    expect(await screen.findByText('8 h')).toBeInTheDocument();
    expect(screen.getByText('80%')).toBeInTheDocument();
    expect(screen.getByText('4 days')).toBeInTheDocument();
    expect(screen.getByText('3.8 / 5')).toBeInTheDocument();
  });

  it('lists study logs with source and focus', async () => {
    mockFetch(() => [200, [{ id: 'l', module: { id: 'm', code: 'IT2030', name: 'DSA', color: '#000' }, sessionId: null, assignmentId: null,
      startedAt: '2026-12-13T13:30:00Z', durationMinutes: 50, source: 'TIMER', pomodoros: 2, focusRating: 4, notes: 'Trees' }]]);
    renderWithProviders(<LogList />);
    expect(await screen.findByText('Timer x2')).toBeInTheDocument();
    expect(screen.getByText('Trees')).toBeInTheDocument();
    expect(screen.getAllByText('50 min').length).toBeGreaterThan(0);
  });
});
