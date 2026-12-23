import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { renderWithProviders, mockFetch } from '@/test/utils';
import { quadrantOf, type Task } from './api';
import { TasksPage } from './pages/TasksPage';
import { ProjectsPage } from './pages/ProjectsPage';

afterEach(() => vi.restoreAllMocks());

const NOW = new Date('2026-12-14T09:00:00Z').getTime();
const inDays = (d: number) => new Date(NOW + d * 86400_000).toISOString();

function task(over: Partial<Task>): Task {
  return {
    id: 't1', project: { id: 'p1', name: 'Café shifts', color: '#6366f1' }, parentId: null, title: 'Write report', description: null,
    priority: 'HIGH', status: 'TODO', dueAt: null, estimateMinutes: 90, tags: ['client'], important: true, urgent: null,
    effectiveUrgent: false, quadrant: 'SCHEDULE', overdue: false, sortOrder: 0, completedAt: null, subtasksDone: 0, subtasksTotal: 0, subtasks: [], ...over,
  };
}

describe('work tasks', () => {
  it('works out the Eisenhower quadrant, with automatic urgency inside 2 days', () => {
    expect(quadrantOf({ important: true, urgent: null, dueAt: inDays(1) }, NOW)).toBe('DO');
    expect(quadrantOf({ important: true, urgent: null, dueAt: inDays(5) }, NOW)).toBe('SCHEDULE');
    expect(quadrantOf({ important: false, urgent: true, dueAt: null }, NOW)).toBe('DELEGATE');
    expect(quadrantOf({ important: false, urgent: false, dueAt: inDays(1) }, NOW)).toBe('ELIMINATE');
  });

  it('lists tasks, filters by status and ticks one off', async () => {
    const fetch = mockFetch((url) => {
      if (url.includes('/done')) return [200, task({ status: 'DONE' })];
      if (url.includes('/api/projects')) return [200, []];
      return [200, [task({ subtasks: [task({ id: 's1', title: 'Collect data', status: 'DONE' })], subtasksDone: 1, subtasksTotal: 1 })]];
    });
    renderWithProviders(<TasksPage />);
    expect(await screen.findByText('Write report')).toBeInTheDocument();
    expect(screen.getByText('#client')).toBeInTheDocument();
    expect(screen.getByText('Est. 1.5 h')).toBeInTheDocument();

    await userEvent.click(screen.getByRole('button', { name: /More filters/ }));
    await userEvent.selectOptions(screen.getByLabelText('Status'), 'IN_PROGRESS');
    await waitFor(() => expect(fetch.mock.calls.some(([u]) => String(u).includes('status=IN_PROGRESS'))).toBe(true));

    await userEvent.click(screen.getByRole('button', { name: 'Mark Write report done' }));
    await waitFor(() => expect(fetch.mock.calls.some(([u, i]) => String(u).endsWith('/api/tasks/t1/done') && (i as RequestInit).method === 'POST')).toBe(true));

    await userEvent.click(screen.getByRole('button', { name: /Subtasks 1\/1/ }));
    expect(screen.getByText('Collect data')).toBeInTheDocument();
  });

  it('shows the board columns and the matrix quadrants', async () => {
    mockFetch((url) => url.includes('/api/projects') ? [200, []] : [200, [
      task({ id: 'a', title: 'Fix bug', status: 'IN_PROGRESS', quadrant: 'DO' }),
      task({ id: 'b', title: 'Tidy desk', status: 'TODO', quadrant: 'ELIMINATE', important: false }),
    ]]);
    renderWithProviders(<TasksPage />);
    await userEvent.click(screen.getByRole('tab', { name: 'Board' }));
    const progress = await screen.findByRole('region', { name: 'In progress' });
    expect(within(progress).getByText('Fix bug')).toBeInTheDocument();
    expect(within(screen.getByRole('region', { name: 'To do' })).getByText('Tidy desk')).toBeInTheDocument();

    await userEvent.click(screen.getByRole('tab', { name: 'Priority matrix' }));
    expect(within(await screen.findByRole('region', { name: 'Do first' })).getByText('Fix bug')).toBeInTheDocument();
    expect(within(screen.getByRole('region', { name: 'Eliminate' })).getByText('Tidy desk')).toBeInTheDocument();
  });

  it('creates a task with a project and tags', async () => {
    const fetch = mockFetch((url, init) => {
      if (url.includes('/api/projects')) return [200, [{ id: 'p1', name: 'Café shifts', color: '#6366f1', archived: false, totalTasks: 0, doneTasks: 0, progress: 0, overdueTasks: 0, description: null, deadline: null }]];
      if (init?.method === 'POST') return [201, task({})];
      return [200, []];
    });
    renderWithProviders(<TasksPage />);
    await userEvent.click(screen.getAllByRole('button', { name: 'New task' })[0]);
    const dialog = await screen.findByRole('dialog');
    await userEvent.type(within(dialog).getByLabelText('Title'), 'Stock count');
    await waitFor(() => expect(within(dialog).getByRole('option', { name: 'Café shifts' })).toBeInTheDocument());
    await userEvent.selectOptions(within(dialog).getByLabelText('Project'), 'p1');
    await userEvent.type(within(dialog).getByLabelText('Tags'), 'inventory, weekend');
    await userEvent.click(within(dialog).getByRole('button', { name: 'Save' }));
    await waitFor(() => {
      const post = fetch.mock.calls.find(([u, i]) => String(u).endsWith('/api/tasks') && (i as RequestInit).method === 'POST');
      expect(JSON.parse(String((post![1] as RequestInit).body))).toMatchObject({ title: 'Stock count', projectId: 'p1', tags: ['inventory', 'weekend'], urgent: null });
    });
  });

  it('shows project progress and overdue counts', async () => {
    mockFetch(() => [200, [{ id: 'p1', name: 'Café shifts', description: 'Weekend job', color: '#6366f1', deadline: '2027-01-31', archived: false, totalTasks: 4, doneTasks: 3, progress: 75, overdueTasks: 1 }]]);
    renderWithProviders(<ProjectsPage />);
    expect(await screen.findByText('Café shifts')).toBeInTheDocument();
    expect(screen.getByText('3 of 4 tasks done')).toBeInTheDocument();
    expect(screen.getByText('1 overdue')).toBeInTheDocument();
  });
});
