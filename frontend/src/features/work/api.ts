import { api } from '@/lib/api';

export type Priority = 'LOW' | 'MEDIUM' | 'HIGH' | 'URGENT';
export type TaskStatus = 'TODO' | 'IN_PROGRESS' | 'REVIEW' | 'DONE';
export type Quadrant = 'DO' | 'SCHEDULE' | 'DELEGATE' | 'ELIMINATE';

export interface Project {
  id: string;
  name: string;
  description: string | null;
  color: string;
  deadline: string | null;
  archived: boolean;
  totalTasks: number;
  doneTasks: number;
  progress: number;
  overdueTasks: number;
}

export interface Task {
  id: string;
  project: { id: string; name: string; color: string } | null;
  parentId: string | null;
  title: string;
  description: string | null;
  priority: Priority;
  status: TaskStatus;
  dueAt: string | null;
  estimateMinutes: number | null;
  tags: string[];
  important: boolean;
  urgent: boolean | null;
  effectiveUrgent: boolean;
  quadrant: Quadrant;
  overdue: boolean;
  sortOrder: number;
  completedAt: string | null;
  subtasksDone: number;
  subtasksTotal: number;
  subtasks: Task[];
}

export interface TaskRequest {
  title: string; description?: string; projectId?: string | null; priority: Priority; status?: TaskStatus;
  dueAt?: string | null; estimateMinutes?: number | null; tags?: string[]; important?: boolean; urgent?: boolean | null;
}

export interface TaskFilter { projectId?: string; status?: TaskStatus; priority?: Priority; tag?: string; q?: string; due?: 'overdue' | 'today' | 'week'; sort?: 'due' | 'priority' | 'created' | 'title' }

export const workApi = {
  projects: (archived = false) => api<Project[]>('/api/projects', { query: { archived } }),
  createProject: (req: { name: string; description?: string; color?: string; deadline?: string | null }) => api<Project>('/api/projects', { method: 'POST', body: req }),
  updateProject: (id: string, req: { name: string; description?: string; color?: string; deadline?: string | null }) => api<Project>(`/api/projects/${id}`, { method: 'PUT', body: req }),
  archiveProject: (id: string, archived: boolean) => api<Project>(`/api/projects/${id}/${archived ? 'archive' : 'unarchive'}`, { method: 'POST' }),
  removeProject: (id: string) => api<void>(`/api/projects/${id}`, { method: 'DELETE' }),
  tasks: (f: TaskFilter = {}) => api<Task[]>('/api/tasks', { query: { ...f } }),
  task: (id: string) => api<Task>(`/api/tasks/${id}`),
  createTask: (req: TaskRequest) => api<Task>('/api/tasks', { method: 'POST', body: req }),
  updateTask: (id: string, req: TaskRequest) => api<Task>(`/api/tasks/${id}`, { method: 'PUT', body: req }),
  removeTask: (id: string) => api<void>(`/api/tasks/${id}`, { method: 'DELETE' }),
  move: (id: string, req: { status: TaskStatus; index?: number }) => api<Task>(`/api/tasks/${id}/move`, { method: 'POST', body: req }),
  quadrant: (id: string, quadrant: Quadrant) => api<Task>(`/api/tasks/${id}/quadrant`, { method: 'POST', body: { quadrant } }),
  addSubtask: (id: string, title: string) => api<Task>(`/api/tasks/${id}/subtasks`, { method: 'POST', body: { title } }),
  setDone: (id: string, done: boolean) => api<Task>(`/api/tasks/${id}/done`, { method: 'POST', body: { done } }),
};

export const PRIORITY_LABEL: Record<Priority, string> = { LOW: 'Low', MEDIUM: 'Medium', HIGH: 'High', URGENT: 'Urgent' };
export const PRIORITY_TONE: Record<Priority, 'neutral' | 'brand' | 'warning' | 'danger'> = { LOW: 'neutral', MEDIUM: 'brand', HIGH: 'warning', URGENT: 'danger' };
export const STATUS_LABEL: Record<TaskStatus, string> = { TODO: 'To do', IN_PROGRESS: 'In progress', REVIEW: 'Review', DONE: 'Done' };
export const STATUSES: TaskStatus[] = ['TODO', 'IN_PROGRESS', 'REVIEW', 'DONE'];
export const QUADRANTS: { key: Quadrant; title: string; hint: string; tone: string }[] = [
  { key: 'DO', title: 'Do first', hint: 'Urgent and important', tone: 'border-danger/40 bg-danger/5' },
  { key: 'SCHEDULE', title: 'Schedule', hint: 'Important, not urgent', tone: 'border-brand/40 bg-brand/5' },
  { key: 'DELEGATE', title: 'Delegate', hint: 'Urgent, not important', tone: 'border-warning/40 bg-warning/5' },
  { key: 'ELIMINATE', title: 'Eliminate', hint: 'Neither', tone: 'border-border bg-surface-2/50' },
];

/** Same rule as the server: an unset urgent flag means "due within 2 days" (E15-05). */
export function quadrantOf(t: { important: boolean; urgent: boolean | null; dueAt: string | null }, now = Date.now()): Quadrant {
  const urgent = t.urgent ?? (t.dueAt != null && new Date(t.dueAt).getTime() - now <= 2 * 86400_000);
  if (t.important) return urgent ? 'DO' : 'SCHEDULE';
  return urgent ? 'DELEGATE' : 'ELIMINATE';
}

export const minutesText = (m: number | null) => (m == null ? '' : m < 60 ? `${m} min` : `${Math.round((m / 60) * 10) / 10} h`);

export const PROJECT_COLORS = ['#6366f1', '#0ea5e9', '#10b981', '#f59e0b', '#ef4444', '#ec4899', '#8b5cf6', '#64748b'];
