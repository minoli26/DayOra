import { api } from '@/lib/api';

export type AssignmentStatus = 'NOT_STARTED' | 'IN_PROGRESS' | 'SUBMITTED' | 'GRADED';
export type ExamType = 'MIDTERM' | 'FINAL' | 'QUIZ' | 'PRACTICAL' | 'VIVA';
export type Urgency = 'OVERDUE' | 'CRITICAL' | 'SOON' | 'LATER';

export interface ModuleTag { id: string; code: string; name: string; color: string }
export interface Subtask { id: string; title: string; done: boolean; sortOrder: number }
export interface Topic { id: string; title: string; covered: boolean }

export interface Assignment {
  id: string;
  module: ModuleTag | null;
  title: string;
  description: string | null;
  dueAt: string;
  weight: number;
  effortHours: number | null;
  difficulty: number;
  status: AssignmentStatus;
  submittedAt: string | null;
  marks: number | null;
  maxMarks: number;
  percent: number | null;
  feedback: string | null;
  gradedAt: string | null;
  urgency: Urgency | null;
  countdown: string | null;
  subtasksDone: number;
  subtasksTotal: number;
  progress: number;
  subtasks: Subtask[];
}

export interface Exam {
  id: string;
  module: ModuleTag | null;
  title: string;
  examType: ExamType;
  startsAt: string;
  durationMinutes: number;
  venue: string | null;
  weight: number;
  marks: number | null;
  maxMarks: number;
  percent: number | null;
  notes: string | null;
  urgency: Urgency | null;
  countdown: string | null;
  topicsCovered: number;
  topicsTotal: number;
  readiness: number;
  topics: Topic[];
}

export interface Deadline {
  kind: 'ASSIGNMENT' | 'EXAM';
  id: string;
  title: string;
  module: ModuleTag | null;
  dueAt: string;
  urgency: Urgency;
  countdown: string;
  weight: number;
  progress: number;
}

export interface AssignmentRequest { moduleId: string; title: string; description?: string; dueAt: string; weight?: number; effortHours?: number; difficulty?: number }
export interface ExamRequest { moduleId: string; title: string; examType: ExamType; startsAt: string; durationMinutes?: number; venue?: string; weight?: number; notes?: string; topics?: string[] }

export const assessmentApi = {
  assignments: (q: { moduleId?: string; status?: AssignmentStatus } = {}) => api<Assignment[]>('/api/assignments', { query: q }),
  createAssignment: (req: AssignmentRequest) => api<Assignment>('/api/assignments', { method: 'POST', body: req }),
  updateAssignment: (id: string, req: AssignmentRequest) => api<Assignment>(`/api/assignments/${id}`, { method: 'PUT', body: req }),
  removeAssignment: (id: string) => api<void>(`/api/assignments/${id}`, { method: 'DELETE' }),
  setStatus: (id: string, status: AssignmentStatus) => api<Assignment>(`/api/assignments/${id}/status`, { method: 'POST', body: { status } }),
  grade: (id: string, req: { marks: number; maxMarks?: number; feedback?: string }) => api<Assignment>(`/api/assignments/${id}/grade`, { method: 'POST', body: req }),
  addSubtask: (id: string, title: string) => api<Assignment>(`/api/assignments/${id}/subtasks`, { method: 'POST', body: { title } }),
  updateSubtask: (id: string, req: { title: string; done: boolean }) => api<Assignment>(`/api/assignment-subtasks/${id}`, { method: 'PUT', body: req }),
  removeSubtask: (id: string) => api<Assignment>(`/api/assignment-subtasks/${id}`, { method: 'DELETE' }),
  exams: (moduleId?: string) => api<Exam[]>('/api/exams', { query: { moduleId } }),
  createExam: (req: ExamRequest) => api<Exam>('/api/exams', { method: 'POST', body: req }),
  updateExam: (id: string, req: ExamRequest) => api<Exam>(`/api/exams/${id}`, { method: 'PUT', body: req }),
  removeExam: (id: string) => api<void>(`/api/exams/${id}`, { method: 'DELETE' }),
  result: (id: string, req: { marks: number; maxMarks?: number }) => api<Exam>(`/api/exams/${id}/result`, { method: 'POST', body: req }),
  addTopic: (id: string, title: string) => api<Exam>(`/api/exams/${id}/topics`, { method: 'POST', body: { title } }),
  updateTopic: (id: string, req: { title: string; covered: boolean }) => api<Exam>(`/api/exam-topics/${id}`, { method: 'PUT', body: req }),
  removeTopic: (id: string) => api<Exam>(`/api/exam-topics/${id}`, { method: 'DELETE' }),
  deadlines: (days = 14) => api<Deadline[]>('/api/deadlines', { query: { days } }),
};

export const STATUS_LABEL: Record<AssignmentStatus, string> = { NOT_STARTED: 'Not started', IN_PROGRESS: 'In progress', SUBMITTED: 'Submitted', GRADED: 'Graded' };
export const STATUS_TONE: Record<AssignmentStatus, 'neutral' | 'brand' | 'warning' | 'success'> = { NOT_STARTED: 'neutral', IN_PROGRESS: 'brand', SUBMITTED: 'warning', GRADED: 'success' };
export const EXAM_TYPE_LABEL: Record<ExamType, string> = { MIDTERM: 'Mid-term', FINAL: 'Final', QUIZ: 'Quiz', PRACTICAL: 'Practical', VIVA: 'Viva' };
export const URGENCY_TONE: Record<Urgency, 'danger' | 'warning' | 'brand' | 'neutral'> = { OVERDUE: 'danger', CRITICAL: 'danger', SOON: 'warning', LATER: 'neutral' };

/** Live countdown text computed in the browser (same rules as the server). */
export function countdown(dueIso: string, now: Date = new Date()): { text: string; urgency: Urgency } {
  const ms = new Date(dueIso).getTime() - now.getTime();
  const overdue = ms < 0;
  const mins = Math.floor(Math.abs(ms) / 60000);
  const days = Math.floor(mins / 1440);
  const hours = Math.floor((mins % 1440) / 60);
  const minutes = mins % 60;
  const p = (n: number, u: string) => `${n} ${u}${n === 1 ? '' : 's'}`;
  const body = days > 0 ? `${p(days, 'day')}${hours ? ` ${p(hours, 'hour')}` : ''}` : hours > 0 ? `${p(hours, 'hour')}${minutes ? ` ${minutes} min` : ''}` : `${minutes} min`;
  const urgency: Urgency = overdue ? 'OVERDUE' : ms < 48 * 3600_000 ? 'CRITICAL' : ms < 7 * 86400_000 ? 'SOON' : 'LATER';
  return { text: overdue ? `overdue by ${body}` : body, urgency };
}

export const assessmentKeys = {
  assignments: (moduleId?: string) => ['assessments', 'assignments', moduleId ?? 'all'] as const,
  exams: (moduleId?: string) => ['assessments', 'exams', moduleId ?? 'all'] as const,
  deadlines: ['assessments', 'deadlines'] as const,
};
