import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { renderWithProviders, mockFetch } from '@/test/utils';
import type { ModuleProgress } from './api';
import { ModuleProgressCard } from './components/ModuleProgressCard';
import { WhatIfView } from './components/WhatIfView';
import { GpaView } from './components/GpaView';

afterEach(() => vi.restoreAllMocks());

const prog = (patch: Partial<ModuleProgress> = {}): ModuleProgress => ({
  module: { id: 'm1', code: 'SE2020', name: 'Architecture', color: '#6366f1' }, semesterId: 's', credits: 3,
  scores: [{ kind: 'ASSIGNMENT', id: 'a', title: 'CW1', date: '2026-10-01T00:00:00Z', percent: 70, weight: 20 }, { kind: 'EXAM', id: 'e', title: 'Mid', date: '2026-11-01T00:00:00Z', percent: 80, weight: 20 }],
  currentAverage: 75, gradedWeight: 40, currentLetter: 'A', trend: 'UP', result: null, ...patch,
});
const scale = [{ letter: 'A', minMark: 75, points: 4 }, { letter: 'B', minMark: 60, points: 3 }, { letter: 'C', minMark: 45, points: 2 }];

describe('academic progress', () => {
  it('module card shows weighted average, trend and graded weight', () => {
    renderWithProviders(<ModuleProgressCard p={prog()} />);
    expect(screen.getByText('75%')).toBeInTheDocument();
    expect(screen.getByText('On track for A')).toBeInTheDocument();
    expect(screen.getByLabelText('Trend up')).toBeInTheDocument();
    expect(screen.getByText(/40% of the module mark/)).toBeInTheDocument();
  });

  it('final result replaces the on-track badge', () => {
    renderWithProviders(<ModuleProgressCard p={prog({ result: { letter: 'B+', points: 3.3, mark: null } })} />);
    expect(screen.getByText('Final B+')).toBeInTheDocument();
  });

  it('GPA view shows cumulative and semester GPA', async () => {
    mockFetch((url) => url.includes('/api/gpa')
      ? [200, { cumulativeGpa: 3.456, totalCredits: 12, semesters: [{ id: 's', name: 'Y2S1', active: true, gpa: 3.5, credits: 15, gradedCredits: 6 }] }]
      : [200, scale]);
    renderWithProviders(<GpaView modules={[prog()]} />);
    expect(await screen.findByText('3.46')).toBeInTheDocument();
    expect(screen.getByText('Y2S1 (current)')).toBeInTheDocument();
    expect(screen.getByText('6 of 15 credits graded')).toBeInTheDocument();
  });

  it('what-if sends expected grades and a target', async () => {
    const fetch = mockFetch((url) => url.includes('/predict')
      ? [200, { semesterGpa: 3.4, cumulativeGpa: 3.31, targetGpa: 3.5, requiredPoints: 3.8, requiredLetter: 'A', achievable: true, remainingCredits: 9 }]
      : [200, scale]);
    renderWithProviders(<WhatIfView modules={[prog(), prog({ module: { id: 'm2', code: 'IT2030', name: 'DSA', color: '#000' }, currentLetter: 'B', currentAverage: 62 })]} />);
    await waitFor(() => expect(screen.getAllByRole('option', { name: 'B' }).length).toBeGreaterThan(0));
    await userEvent.selectOptions(screen.getByLabelText('Expected grade for IT2030'), 'C');
    await userEvent.type(screen.getByLabelText('Target GPA (optional)'), '3.5');
    await userEvent.click(screen.getByRole('button', { name: 'Predict' }));
    expect(await screen.findByText('3.40')).toBeInTheDocument();
    expect(screen.getByText('A average')).toBeInTheDocument();
    const call = fetch.mock.calls.find(([u]) => String(u).includes('/predict'));
    expect(JSON.parse(String(call?.[1]?.body))).toEqual({ expected: [{ moduleId: 'm1', letter: 'A' }, { moduleId: 'm2', letter: 'C' }], targetGpa: 3.5 });
  });
});
