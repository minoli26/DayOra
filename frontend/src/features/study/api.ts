import { api } from '@/lib/api';

export type SlotType = 'LECTURE' | 'LAB' | 'TUTORIAL';

export interface Semester {
  id: string;
  name: string;
  startDate: string;
  endDate: string;
  active: boolean;
  archived: boolean;
  moduleCount: number;
  totalCredits: number;
  weekNumber: number;
  totalWeeks: number;
}

export interface StudyModule {
  id: string;
  semesterId: string;
  code: string;
  name: string;
  credits: number;
  lecturer: string | null;
  color: string;
  weeklySlots: number;
  weeklyHours: number;
}

export interface Slot {
  id: string;
  moduleId: string;
  dayOfWeek: number;
  startTime: string;
  endTime: string;
  type: SlotType;
  venue: string | null;
  link: string | null;
  fixed: boolean;
}

export interface SummaryItem {
  key: string;
  label: string;
  value: string;
  tone: 'neutral' | 'success' | 'warning' | 'danger';
  order: number;
}

export interface ModuleDetail {
  module: StudyModule;
  semester: Semester;
  slots: Slot[];
  summary: SummaryItem[];
}

export interface ClassItem {
  slotId: string;
  moduleId: string;
  moduleCode: string;
  moduleName: string;
  color: string;
  date: string;
  startTime: string;
  endTime: string;
  type: SlotType;
  venue: string | null;
  link: string | null;
  fixed: boolean;
}

export interface SemesterRequest { name: string; startDate: string; endDate: string; active?: boolean }
export interface ModuleRequest { semesterId: string; code: string; name: string; credits: number; lecturer?: string; color?: string }
export interface SlotRequest { dayOfWeek: number; startTime: string; endTime: string; type: SlotType; venue?: string; link?: string; fixed?: boolean }

export const studyApi = {
  semesters: () => api<Semester[]>('/api/semesters'),
  // 204 when there is no active semester: return null, because React Query rejects undefined data
  activeSemester: () => api<Semester | undefined>('/api/semesters/active').then((s) => s ?? null),
  createSemester: (req: SemesterRequest) => api<Semester>('/api/semesters', { method: 'POST', body: req }),
  updateSemester: (id: string, req: SemesterRequest) => api<Semester>(`/api/semesters/${id}`, { method: 'PUT', body: req }),
  activate: (id: string) => api<Semester>(`/api/semesters/${id}/activate`, { method: 'POST' }),
  archive: (id: string) => api<Semester>(`/api/semesters/${id}/archive`, { method: 'POST' }),
  removeSemester: (id: string) => api<void>(`/api/semesters/${id}`, { method: 'DELETE' }),
  modules: (semesterId?: string) => api<StudyModule[]>('/api/modules', { query: { semesterId } }),
  module: (id: string) => api<ModuleDetail>(`/api/modules/${id}`),
  createModule: (req: ModuleRequest) => api<StudyModule>('/api/modules', { method: 'POST', body: req }),
  updateModule: (id: string, req: ModuleRequest) => api<StudyModule>(`/api/modules/${id}`, { method: 'PUT', body: req }),
  removeModule: (id: string) => api<void>(`/api/modules/${id}`, { method: 'DELETE' }),
  addSlot: (moduleId: string, req: SlotRequest) => api<Slot>(`/api/modules/${moduleId}/slots`, { method: 'POST', body: req }),
  updateSlot: (id: string, req: SlotRequest) => api<Slot>(`/api/lecture-slots/${id}`, { method: 'PUT', body: req }),
  removeSlot: (id: string) => api<void>(`/api/lecture-slots/${id}`, { method: 'DELETE' }),
  timetable: (from: string, to: string) => api<ClassItem[]>('/api/timetable', { query: { from, to } }),
};

export const DAYS = ['Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday', 'Sunday'];
export const SLOT_TYPE_LABEL: Record<SlotType, string> = { LECTURE: 'Lecture', LAB: 'Lab', TUTORIAL: 'Tutorial' };
export const MODULE_COLORS = ['#6366f1', '#0ea5e9', '#14b8a6', '#22c55e', '#f59e0b', '#f97316', '#ef4444', '#ec4899', '#a855f7', '#64748b'];

/** "08:30:00" -> "08:30" */
export const hhmm = (t: string) => t.slice(0, 5);

/** Monday of the week that contains the date (local time). */
export function mondayOf(d: Date = new Date()): Date {
  const x = new Date(d.getFullYear(), d.getMonth(), d.getDate());
  const offset = (x.getDay() + 6) % 7;
  x.setDate(x.getDate() - offset);
  return x;
}

export function addDays(d: Date, n: number): Date {
  const x = new Date(d);
  x.setDate(x.getDate() + n);
  return x;
}

/** Shared query keys so other study features can refresh module data. */
export const studyKeys = {
  modules: (semesterId?: string) => ['study', 'modules', semesterId ?? 'active'] as const,
  module: (id: string) => ['study', 'module', id] as const,
  semesters: ['study', 'semesters'] as const,
  timetable: (from: string, to: string) => ['study', 'timetable', from, to] as const,
};
