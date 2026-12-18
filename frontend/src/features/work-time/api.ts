import { api } from '@/lib/api';

export interface Ref { id: string; name: string; color: string }

export interface Meeting {
  id: string; title: string; startsAt: string; endsAt: string; location: string | null; link: string | null;
  notes: string | null; reminderMinutes: number | null; project: Ref | null;
}
export interface MeetingRequest {
  title: string; startsAt: string; endsAt: string; location?: string; link?: string; notes?: string; reminderMinutes?: number | null; projectId?: string | null;
}

export interface Shift {
  id: string; title: string; days: number[]; startTime: string; endTime: string; fromDate: string; toDate: string | null;
  location: string | null; fixed: boolean; color: string; minutesPerWeek: number;
}
export interface ShiftRequest {
  title: string; days: number[]; startTime: string; endTime: string; fromDate: string; toDate?: string | null; location?: string; fixed: boolean; color?: string;
}

export interface ScheduleItem {
  kind: 'MEETING' | 'SHIFT'; id: string; title: string; startsAt: string; endsAt: string;
  location: string | null; link: string | null; color: string; fixed: boolean;
}

export interface TimeEntry {
  id: string; task: { id: string; title: string } | null; project: Ref | null; description: string | null;
  startedAt: string; endedAt: string | null; minutes: number; running: boolean; source: 'TIMER' | 'MANUAL';
}
export interface EntryRequest { taskId?: string | null; projectId?: string | null; description?: string; startedAt: string; endedAt: string }

export interface EstimateRow { id: string | null; title: string; project: Ref | null; estimateMinutes: number | null; actualMinutes: number; variancePercent: number | null }
export interface TimeReport { from: string; to: string; totalMinutes: number; tasks: EstimateRow[]; projects: EstimateRow[] }

export type WorkloadCategory = 'CLASSES' | 'STUDY' | 'WORK' | 'PERSONAL';
export interface WorkloadDay { date: string; minutes: Record<WorkloadCategory, number>; totalMinutes: number }
export interface Workload {
  weekStart: string; weekEnd: string; limitHours: number; totalMinutes: number; percent: number; overloaded: boolean;
  categories: Record<WorkloadCategory, number>; days: WorkloadDay[];
  history: { weekStart: string; totalMinutes: number; categories: Record<WorkloadCategory, number> }[];
}

export const workTimeApi = {
  meetings: (from: string, to: string) => api<Meeting[]>('/api/meetings', { query: { from, to } }),
  createMeeting: (req: MeetingRequest) => api<Meeting>('/api/meetings', { method: 'POST', body: req }),
  updateMeeting: (id: string, req: MeetingRequest) => api<Meeting>(`/api/meetings/${id}`, { method: 'PUT', body: req }),
  removeMeeting: (id: string) => api<void>(`/api/meetings/${id}`, { method: 'DELETE' }),
  shifts: () => api<Shift[]>('/api/shifts'),
  createShift: (req: ShiftRequest) => api<Shift>('/api/shifts', { method: 'POST', body: req }),
  updateShift: (id: string, req: ShiftRequest) => api<Shift>(`/api/shifts/${id}`, { method: 'PUT', body: req }),
  removeShift: (id: string) => api<void>(`/api/shifts/${id}`, { method: 'DELETE' }),
  schedule: (from: string, to: string) => api<ScheduleItem[]>('/api/work-schedule', { query: { from, to } }),
  entries: (from: string, to: string) => api<TimeEntry[]>('/api/time-entries', { query: { from, to } }),
  // 204 when no timer is running: return null, because React Query rejects undefined data
  running: () => api<TimeEntry | undefined>('/api/time-entries/running').then((e) => e ?? null),
  start: (req: { taskId?: string | null; projectId?: string | null; description?: string }) => api<TimeEntry>('/api/time-entries/start', { method: 'POST', body: req }),
  stop: () => api<TimeEntry>('/api/time-entries/stop', { method: 'POST' }),
  createEntry: (req: EntryRequest) => api<TimeEntry>('/api/time-entries', { method: 'POST', body: req }),
  updateEntry: (id: string, req: EntryRequest) => api<TimeEntry>(`/api/time-entries/${id}`, { method: 'PUT', body: req }),
  removeEntry: (id: string) => api<void>(`/api/time-entries/${id}`, { method: 'DELETE' }),
  report: (from: string, to: string) => api<TimeReport>('/api/time-report', { query: { from, to } }),
  workload: (weekStart?: string) => api<Workload>('/api/workload', { query: { weekStart } }),
  setLimit: (weeklyLimitHours: number) => api<{ weeklyLimitHours: number }>('/api/workload/settings', { method: 'PUT', body: { weeklyLimitHours } }),
};

export const DAY_NAMES = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'];
export const CATEGORY_LABEL: Record<WorkloadCategory, string> = { CLASSES: 'Classes', STUDY: 'Study', WORK: 'Work', PERSONAL: 'Personal' };
export const CATEGORIES: WorkloadCategory[] = ['CLASSES', 'STUDY', 'WORK', 'PERSONAL'];

/** Theme-aware colours for the four life areas, read from the CSS variables. */
export function categoryColors(): Record<WorkloadCategory, string> {
  const css = getComputedStyle(document.documentElement);
  const rgb = (name: string, fallback: string) => {
    const v = css.getPropertyValue(name).trim();
    return v ? `rgb(${v.split(' ').join(',')})` : fallback;
  };
  return { CLASSES: rgb('--brand-2', '#4f46e5'), STUDY: rgb('--brand', '#0d9488'), WORK: rgb('--warning', '#d97706'), PERSONAL: rgb('--accent', '#7c3aed') };
}

export const hoursText = (m: number) => {
  const h = Math.floor(m / 60);
  const r = Math.round(m % 60);
  return h === 0 ? `${r}m` : r === 0 ? `${h}h` : `${h}h ${r}m`;
};

/** Elapsed time of a running timer as h:mm:ss. */
export function elapsed(startedAt: string, now = Date.now()) {
  const s = Math.max(0, Math.floor((now - new Date(startedAt).getTime()) / 1000));
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${Math.floor(s / 3600)}:${pad(Math.floor((s % 3600) / 60))}:${pad(s % 60)}`;
}

export function mondayOf(d: Date) {
  const x = new Date(d.getFullYear(), d.getMonth(), d.getDate());
  x.setDate(x.getDate() - ((x.getDay() + 6) % 7));
  return x;
}

export function addDays(d: Date, n: number) {
  const x = new Date(d);
  x.setDate(x.getDate() + n);
  return x;
}

export const SHIFT_COLORS = ['#d97706', '#0ea5e9', '#10b981', '#ec4899', '#64748b'];
