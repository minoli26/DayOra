import { api } from '@/lib/api';

export interface GradeBand { letter: string; minMark: number; points: number }
export interface Score { kind: 'ASSIGNMENT' | 'EXAM'; id: string; title: string; date: string; percent: number; weight: number }

export interface ModuleProgress {
  module: { id: string; code: string; name: string; color: string };
  semesterId: string;
  credits: number;
  scores: Score[];
  currentAverage: number | null;
  gradedWeight: number;
  currentLetter: string | null;
  trend: 'UP' | 'DOWN' | 'FLAT' | null;
  result: { letter: string; points: number; mark: number | null } | null;
}

export interface SemesterGpa { id: string; name: string; active: boolean; gpa: number | null; credits: number; gradedCredits: number }
export interface GpaSummary { semesters: SemesterGpa[]; cumulativeGpa: number | null; totalCredits: number }

export interface Prediction {
  semesterGpa: number | null;
  cumulativeGpa: number | null;
  targetGpa: number | null;
  requiredPoints: number | null;
  requiredLetter: string | null;
  achievable: boolean | null;
  remainingCredits: number;
}

export const progressApi = {
  modules: () => api<ModuleProgress[]>('/api/progress/modules'),
  scale: () => api<GradeBand[]>('/api/grade-scale'),
  saveScale: (bands: GradeBand[]) => api<GradeBand[]>('/api/grade-scale', { method: 'PUT', body: bands }),
  resetScale: () => api<GradeBand[]>('/api/grade-scale/reset', { method: 'POST' }),
  setResult: (moduleId: string, req: { letter?: string; mark?: number }) => api<ModuleProgress>(`/api/modules/${moduleId}/result`, { method: 'PUT', body: req }),
  clearResult: (moduleId: string) => api<void>(`/api/modules/${moduleId}/result`, { method: 'DELETE' }),
  gpa: () => api<GpaSummary>('/api/gpa'),
  predict: (req: { expected: { moduleId: string; letter: string }[]; targetGpa?: number }) => api<Prediction>('/api/gpa/predict', { method: 'POST', body: req }),
};

export const fmtGpa = (g: number | null | undefined) => (g == null ? '-' : g.toFixed(2));
