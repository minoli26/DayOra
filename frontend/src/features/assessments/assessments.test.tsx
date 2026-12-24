import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { renderWithProviders, mockFetch } from '@/test/utils';
import { countdown, type Assignment, type Exam } from './api';
import { ExamCard } from './components/ExamCard';
import { AssignmentCard } from './components/AssignmentCard';
import { DeadlinesWidget } from './widgets/DeadlinesWidget';

const inHours = (h: number) => new Date(Date.now() + h * 3600_000).toISOString();
const assignment = (patch: Partial<Assignment> = {}): Assignment => ({
  id: 'a1', module: { id: 'm1', code: 'SE2020', name: 'Architecture', color: '#6366f1' }, title: 'Design report', description: null,
  dueAt: inHours(30.5), weight: 30, effortHours: 12, difficulty: 4, status: 'IN_PROGRESS', submittedAt: null, marks: null, maxMarks: 100,
  percent: null, feedback: null, gradedAt: null, urgency: 'CRITICAL', countdown: '1 day 6 hours', subtasksDone: 1, subtasksTotal: 3, progress: 33,
  subtasks: [{ id: 's1', title: 'Outline', done: true, sortOrder: 0 }, { id: 's2', title: 'Draft', done: false, sortOrder: 1 }, { id: 's3', title: 'Proofread', done: false, sortOrder: 2 }],
  ...patch,
});

afterEach(() => vi.restoreAllMocks());

describe('assignments and exams', () => {
  it('countdown follows the server rules', () => {
    const now = new Date('2026-12-14T10:00:00Z');
    expect(countdown('2026-12-17T14:00:00Z', now)).toEqual({ text: '3 days 4 hours', urgency: 'SOON' });
    expect(countdown('2026-12-14T15:20:00Z', now)).toEqual({ text: '5 hours 20 min', urgency: 'CRITICAL' });
    expect(countdown('2026-12-12T10:00:00Z', now)).toEqual({ text: 'overdue by 2 days', urgency: 'OVERDUE' });
    expect(countdown('2026-12-30T10:00:00Z', now).urgency).toBe('LATER');
  });

  it('shows status, countdown and checklist progress', async () => {
    renderWithProviders(<AssignmentCard assignment={assignment()} />);
    expect(screen.getByText('In progress')).toBeInTheDocument();
    expect(screen.getByText(/1 day 6 hours left/)).toBeInTheDocument();
    expect(screen.getByText('Checklist 1/3 (33%)')).toBeInTheDocument();
    await userEvent.click(screen.getByText('Checklist 1/3 (33%)'));
    expect(screen.getByLabelText('Outline')).toBeChecked();
    expect(screen.getByRole('button', { name: 'Mark submitted' })).toBeInTheDocument();
  });

  it('ticking a step saves it', async () => {
    const fetch = mockFetch(() => [200, assignment()]);
    renderWithProviders(<AssignmentCard assignment={assignment()} />);
    await userEvent.click(screen.getByText(/Checklist/));
    await userEvent.click(screen.getByLabelText('Draft'));
    await waitFor(() => expect(fetch).toHaveBeenCalled());
    const [url, init] = fetch.mock.calls[0];
    expect(String(url)).toContain('/api/assignment-subtasks/s2');
    expect(JSON.parse(String(init?.body))).toEqual({ title: 'Draft', done: true });
  });

  it('graded work shows marks and feedback', () => {
    renderWithProviders(<AssignmentCard assignment={assignment({ status: 'GRADED', marks: 72, maxMarks: 80, percent: 90, feedback: 'Well argued', progress: 100 })} onGrade={() => {}} />);
    expect(screen.getByText('72 / 80')).toBeInTheDocument();
    expect(screen.getByText(/Well argued/)).toBeInTheDocument();
    expect(screen.queryByText(/left/)).not.toBeInTheDocument();
  });

  it('deadlines widget lists assignments and exams', async () => {
    mockFetch(() => [200, [
      { kind: 'ASSIGNMENT', id: '1', title: 'Report', module: { id: 'm', code: 'SE2020', name: 'A', color: '#000' }, dueAt: inHours(5), urgency: 'CRITICAL', countdown: '', weight: 30, progress: 50 },
      { kind: 'EXAM', id: '2', title: 'Final', module: { id: 'm', code: 'SE2020', name: 'A', color: '#000' }, dueAt: inHours(100), urgency: 'SOON', countdown: '', weight: 60, progress: 0 },
    ]]);
    renderWithProviders(<DeadlinesWidget />);
    expect(await screen.findByText('Report')).toBeInTheDocument();
    expect(screen.getByText('Exam: Final')).toBeInTheDocument();
    expect(screen.getByText(/50% done/)).toBeInTheDocument();
  });
});

describe('exam topics', () => {
  it('removes a topic', async () => {
    const exam = { id: 'e1', title: 'Final', examType: 'FINAL', module: { id: 'm', code: 'SE2020', name: 'x', color: '#6366f1' }, startsAt: inHours(48),
      durationMinutes: 120, weight: 60, topicsTotal: 1, topicsCovered: 0, readiness: 0, topics: [{ id: 't1', title: 'Tpyo', covered: false }] } as unknown as Exam;
    const fetch = mockFetch(() => [200, { ...exam, topics: [] }]);
    renderWithProviders(<ExamCard exam={exam} />);
    await userEvent.click(screen.getByRole('button', { name: 'Remove topic Tpyo' }));
    await waitFor(() => expect(fetch).toHaveBeenCalledWith('/api/exam-topics/t1', expect.objectContaining({ method: 'DELETE' })));
  });
});
