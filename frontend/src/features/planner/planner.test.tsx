import { fireEvent, screen, waitFor, within } from '@testing-library/react';
import { mockFetch, renderWithProviders } from '@/test/utils';
import { PlannerPage } from './pages/PlannerPage';
import { PriorityList } from './components/PriorityList';
import { SettingsCard } from './components/SettingsCard';
import { AddBlockModal } from './components/AddBlockModal';
import type { PlanItem, PlanView } from './api';

afterEach(() => vi.restoreAllMocks());

const settings = { windows: ['EVENING' as const], maxMinutesPerDay: 180, blockMinutes: 60, breakMinutes: 15, horizonDays: 7, includeWeekends: true, autoReplan: true, lastReplanAt: null, lastReplanReason: null };

const item = (over: Partial<PlanItem> = {}): PlanItem => ({
  kind: 'ASSIGNMENT', id: 'a1', moduleId: 'm1', moduleCode: 'SE2020', color: '#4f46e5', title: 'Design report',
  deadline: '2026-12-27T18:30:00Z', effortHours: 6, progress: 0, remainingMinutes: 360, acceptedMinutes: 60,
  proposedMinutes: 120, unplannedMinutes: 180,
  priority: { urgency: 0.81, weight: 0.6, effort: 0.3, difficulty: 0.5, score: 61.9, daysLeft: 4 },
  risk: { unplannedMinutes: 180, freeMinutes: 1200, usableMinutes: 540, risk: 0.33, level: 'LOW', extraBlocks: 3 },
  ...over,
});

const view = (over: Partial<PlanView> = {}): PlanView => ({
  settings, from: '2026-12-23', to: '2026-12-29', busy: [],
  blocks: [
    { id: 'b1', itemType: 'ASSIGNMENT', itemId: 'a1', moduleId: 'm1', moduleCode: 'SE2020', color: '#4f46e5', title: 'Work on: Design report', start: '2026-12-23T12:30:00Z', end: '2026-12-23T13:30:00Z', minutes: 60, status: 'PROPOSED', locked: false, sessionId: null, priority: 61.9, penalty: 0.4, reason: 'Priority 62 · work on the assignment · your preferred time' },
    { id: 'b2', itemType: 'ASSIGNMENT', itemId: 'a1', moduleId: 'm1', moduleCode: 'SE2020', color: '#4f46e5', title: 'Work on: Design report', start: '2026-12-24T12:30:00Z', end: '2026-12-24T13:30:00Z', minutes: 60, status: 'PROPOSED', locked: false, sessionId: null, priority: 61.9, penalty: 0.6, reason: 'Priority 62' },
  ],
  items: [item()], proposedMinutes: 120, acceptedMinutes: 60, missedBlocks: 0,
  ...over,
});

describe('study planner page (E24)', () => {
  it('shows the plan summary and accepts every proposed block', async () => {
    let accepted: unknown;
    mockFetch((url, init) => {
      if (url.endsWith('/api/planner/accept')) { accepted = JSON.parse(String(init?.body)); return [200, { accepted: 2, skipped: 0, problems: [] }]; }
      return url.endsWith('/api/planner') ? [200, view()] : [404, {}];
    });
    renderWithProviders(<PlannerPage />, { route: '/planner' });
    await screen.findByText(/2 new blocks wait for your review/);
    const hero = screen.getByRole('region', { name: 'Study plan summary' });
    expect(hero).toHaveTextContent('3 hof study planned');
    fireEvent.click(within(hero).getByRole('button', { name: /Accept all 2/ }));
    await waitFor(() => expect(accepted).toEqual({ ids: [] }));
    expect(await screen.findByRole('status')).toHaveTextContent('2 blocks added to your calendar.');
  });

  it('warns about a deadline at risk with the hours needed and free', async () => {
    mockFetch((url) => !url.endsWith('/api/planner') ? [404, {}] : [200, view({ items: [item({ title: 'Final project', risk: { unplannedMinutes: 1800, freeMinutes: 600, usableMinutes: 300, risk: 6, level: 'HIGH', extraBlocks: 30 } })] })]);
    renderWithProviders(<PlannerPage />, { route: '/planner' });
    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('Final project may not get done in time');
    expect(alert).toHaveTextContent('30 h');
    expect(alert).toHaveTextContent('5 h');
    expect(alert).toHaveTextContent('Add 30 extra study blocks');
  });
});

describe('priority list (E24-01)', () => {
  it('shows the score, its parts and how much is planned', () => {
    renderWithProviders(<PriorityList items={[item()]} />);
    expect(screen.getByText('62')).toBeInTheDocument();
    const parts = screen.getByLabelText('Parts of the priority score');
    expect(parts).toHaveTextContent('Urgency81%');
    expect(parts).toHaveTextContent('Grade weight60%');
    expect(screen.getByText('3 h of 6 h')).toBeInTheDocument();
    expect(screen.getByText('3 h did not fit in the next days.')).toBeInTheDocument();
  });
});

describe('planner preferences (E24-03)', () => {
  it('needs at least one time of day and saves the chosen windows', () => {
    const onSave = vi.fn();
    renderWithProviders(<SettingsCard settings={settings} onSave={onSave} saving={false} />);
    fireEvent.click(screen.getByRole('button', { name: /Evening/ }));
    expect(screen.getByText('Choose at least one time of day.')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Save and re-plan' })).toBeDisabled();
    fireEvent.click(screen.getByRole('button', { name: /Morning/ }));
    fireEvent.click(screen.getByRole('button', { name: 'Save and re-plan' }));
    expect(onSave).toHaveBeenCalledWith(expect.objectContaining({ windows: ['MORNING'], maxMinutesPerDay: 180 }));
  });
});

describe('adding a study block by clicking the week (E24-04)', () => {
  it('lists what can be studied then, and adds it to the calendar with the chosen length', () => {
    const onAdd = vi.fn();
    const late = item({ id: 'a2', title: 'Old essay', deadline: '2026-12-20T10:00:00Z' });
    renderWithProviders(<AddBlockModal start={new Date('2026-12-24T10:00:00Z')} end={new Date('2026-12-24T10:30:00Z')}
      items={[item(), late]} defaultMinutes={60} onClose={() => undefined} onAdd={onAdd} pending={false} />);
    expect(screen.getByRole('button', { name: /Design report/ })).toHaveAttribute('aria-pressed', 'true');
    // a deadline before the picked time cannot use it
    expect(screen.queryByRole('button', { name: /Old essay/ })).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole('radio', { name: '1.5 h' }));
    fireEvent.click(screen.getByRole('button', { name: 'Add to my calendar' }));
    expect(onAdd).toHaveBeenCalledWith(expect.objectContaining({ id: 'a1' }), 90, true);
  });

  it('says so when a new plan comes out the same instead of seeming to do nothing', async () => {
    mockFetch((url) => (url.endsWith('/api/planner') || url.endsWith('/api/planner/generate') ? [200, view()] : [404, {}]));
    renderWithProviders(<PlannerPage />, { route: '/planner' });
    fireEvent.click(await screen.findByRole('button', { name: /Make a new plan/ }));
    expect(await screen.findByRole('status')).toHaveTextContent('Your plan is already the best fit');
  });
});
