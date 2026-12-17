import { api } from '@/lib/api';

export interface ModuleTag { id: string; code: string; name: string; color: string }
export type SessionStatus = 'PLANNED' | 'DONE' | 'SKIPPED';
export type LogSource = 'TIMER' | 'MANUAL';

export interface StudySession {
  id: string;
  module: ModuleTag | null;
  assignmentId: string | null;
  title: string;
  plannedStart: string;
  plannedEnd: string;
  plannedMinutes: number;
  status: SessionStatus;
  notes: string | null;
  loggedMinutes: number;
}

export interface StudyLog {
  id: string;
  module: ModuleTag | null;
  sessionId: string | null;
  assignmentId: string | null;
  startedAt: string;
  durationMinutes: number;
  source: LogSource;
  pomodoros: number;
  focusRating: number | null;
  notes: string | null;
}

export interface StudyStats {
  from: string;
  to: string;
  plannedMinutes: number;
  actualMinutes: number;
  completion: number;
  sessionsLogged: number;
  pomodoros: number;
  averageFocus: number | null;
  streakDays: number;
  modules: { module: ModuleTag | null; plannedMinutes: number; actualMinutes: number; completion: number }[];
  weeks: { weekStart: string; plannedMinutes: number; actualMinutes: number }[];
}

export interface SessionRequest { moduleId: string; assignmentId?: string; title?: string; plannedStart: string; plannedMinutes: number; notes?: string }
export interface LogRequest {
  moduleId: string; sessionId?: string; assignmentId?: string; startedAt: string; durationMinutes: number;
  source?: LogSource; pomodoros?: number; focusRating?: number; notes?: string;
}

export const studySessionApi = {
  sessions: (from: string, to: string) => api<StudySession[]>('/api/study-sessions', { query: { from, to } }),
  plan: (req: SessionRequest) => api<StudySession>('/api/study-sessions', { method: 'POST', body: req }),
  update: (id: string, req: SessionRequest) => api<StudySession>(`/api/study-sessions/${id}`, { method: 'PUT', body: req }),
  skip: (id: string) => api<StudySession>(`/api/study-sessions/${id}/skip`, { method: 'POST' }),
  removeSession: (id: string) => api<void>(`/api/study-sessions/${id}`, { method: 'DELETE' }),
  logs: (q: { from?: string; to?: string; moduleId?: string } = {}) => api<StudyLog[]>('/api/study-logs', { query: q }),
  log: (req: LogRequest) => api<StudyLog>('/api/study-logs', { method: 'POST', body: req }),
  updateLog: (id: string, req: LogRequest) => api<StudyLog>(`/api/study-logs/${id}`, { method: 'PUT', body: req }),
  removeLog: (id: string) => api<void>(`/api/study-logs/${id}`, { method: 'DELETE' }),
  stats: (weeks = 8) => api<StudyStats>('/api/study-stats', { query: { weeks } }),
};

/** 95 -> "1 h 35 min" */
export function minutesLabel(m: number): string {
  const h = Math.floor(m / 60);
  const r = Math.round(m % 60);
  if (!h) return `${r} min`;
  return r ? `${h} h ${r} min` : `${h} h`;
}
