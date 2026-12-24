import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { Route, Routes } from 'react-router-dom';
import { renderWithProviders, mockFetch } from '@/test/utils';
import { addDays, hhmm, mondayOf } from './api';
import { ModulesPage } from './pages/ModulesPage';
import { ModuleDetailPage } from './pages/ModuleDetailPage';
import { SemesterModal } from './components/SemesterModal';
import { TimetablePage } from './pages/TimetablePage';
import { isoDate } from '@/lib/format';

const semester = { id: 's1', name: 'Year 2 Semester 1', startDate: '2026-09-07', endDate: '2027-01-15', active: true, archived: false, moduleCount: 1, totalCredits: 3, weekNumber: 15, totalWeeks: 19 };
const mod = { id: 'm1', semesterId: 's1', code: 'SE2020', name: 'Software Architecture', credits: 3, lecturer: 'Dr. Fernando', color: '#6366f1', weeklySlots: 1, weeklyHours: 2 };

afterEach(() => vi.restoreAllMocks());

describe('study - academic structure', () => {
  it('mondayOf returns the Monday of the week', () => {
    expect(isoDate(mondayOf(new Date(2026, 11, 16)))).toBe('2026-12-14');
    expect(isoDate(mondayOf(new Date(2026, 11, 20)))).toBe('2026-12-14');
    expect(isoDate(addDays(new Date(2026, 11, 14), 6))).toBe('2026-12-20');
    expect(hhmm('08:30:00')).toBe('08:30');
  });

  it('asks to start a semester when none is active', async () => {
    mockFetch(() => [204, undefined]);
    renderWithProviders(<ModulesPage />);
    expect(await screen.findByText('Start your semester')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Save semester' })).toBeDisabled();
    // an empty (204) answer must not show an error banner
    await waitFor(() => expect(screen.queryByText(/is undefined/)).not.toBeInTheDocument());
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });

  it('lists modules of the active semester with week progress', async () => {
    mockFetch((url) => (url.includes('/api/semesters/active') ? [200, semester] : [200, [mod]]));
    renderWithProviders(<ModulesPage />);
    expect(await screen.findByText('Software Architecture')).toBeInTheDocument();
    expect(screen.getByText('Week 15 of 19')).toBeInTheDocument();
    expect(screen.getByText(/1 classes a week/)).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Add module' }));
    expect(await screen.findByLabelText('Code')).toBeInTheDocument();
  });

  it('shows weekly classes in the timetable', async () => {
    const monday = isoDate(mondayOf());
    mockFetch((url) => {
      if (url.includes('/api/timetable')) {
        return [200, [{ slotId: 'x', moduleId: 'm1', moduleCode: 'SE2020', moduleName: 'Software Architecture', color: '#6366f1', date: monday,
          startTime: '08:30:00', endTime: '10:30:00', type: 'LECTURE', venue: 'Main Hall A', link: null, fixed: true }]];
      }
      return [200, [mod]];
    });
    renderWithProviders(<TimetablePage />);
    expect(await screen.findByText('Main Hall A')).toBeInTheDocument();
    expect(screen.getByText('08:30 - 10:30')).toBeInTheDocument();
    expect(screen.getByLabelText('Fixed')).toBeInTheDocument();
  });

  it('module detail shows the summary facts and timetable', async () => {
    mockFetch(() => [200, { module: mod, semester, summary: [{ key: 'next', label: 'Next deadline', value: 'in 3 days', tone: 'warning', order: 1 }],
      slots: [{ id: 'sl', moduleId: 'm1', dayOfWeek: 1, startTime: '08:30:00', endTime: '10:30:00', type: 'LECTURE', venue: 'Hall A', link: 'https://x.y', fixed: true }] }]);
    renderWithProviders(<Routes><Route path="/study/modules/:id" element={<ModuleDetailPage />} /></Routes>, { route: '/study/modules/m1' });
    expect(await screen.findByRole('heading', { name: 'Software Architecture' })).toBeInTheDocument();
    expect(screen.getByText('Next deadline')).toBeInTheDocument();
    expect(screen.getByText('Monday')).toBeInTheDocument();
    await waitFor(() => expect(screen.getByRole('link', { name: /Join/ })).toHaveAttribute('href', 'https://x.y'));
  });
});

describe('deleting a semester', () => {
  it('says what is lost and deletes only after confirming', async () => {
    const fetch = mockFetch((_url, init) => (init?.method === 'DELETE' ? [204, undefined] : [200, [semester]]));
    const deletes = () => fetch.mock.calls.filter(([, init]) => init?.method === 'DELETE').map(([url]) => String(url));
    renderWithProviders(<SemesterModal open onClose={() => undefined} />);
    await userEvent.click(await screen.findByRole('button', { name: 'Delete Year 2 Semester 1' }));
    expect(screen.getByText(/also deletes its 1 module/)).toBeInTheDocument();
    expect(deletes()).toHaveLength(0);
    await userEvent.click(screen.getByRole('button', { name: 'Delete semester' }));
    await waitFor(() => expect(deletes()).toEqual(['/api/semesters/s1']));
  });
});
