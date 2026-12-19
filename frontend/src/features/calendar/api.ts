import { api } from '@/lib/api';

export type SourceType =
  | 'LECTURE' | 'EXAM' | 'ASSIGNMENT' | 'STUDY_SESSION'
  | 'MEETING' | 'SHIFT' | 'WORK_TASK'
  | 'PERSONAL_TASK' | 'ROUTINE'
  | 'BILL' | 'INCOME'
  | 'CUSTOM';
export type CalendarCategory = 'STUDY' | 'WORK' | 'PERSONAL' | 'FINANCE' | 'OTHER';
export type MoveScope = 'THIS' | 'ALL';

/** One entry on the unified timeline (E18-01). */
export interface CalendarItem {
  id: string;
  sourceType: SourceType;
  sourceId: string;
  title: string;
  start: string;
  end: string;
  allDay: boolean;
  category: CalendarCategory;
  color: string | null;
  fixed: boolean;
  recurring: boolean;
  movable: boolean;
  blocking: boolean;
  location: string | null;
  link: string | null;
  moduleId: string | null;
  detail: string | null;
}

export interface TimeSlot {
  start: string;
  end: string;
}

export interface FreeSlot extends TimeSlot {
  minutes: number;
}

export interface CheckResult {
  conflict: boolean;
  conflicts: CalendarItem[];
  alternatives: TimeSlot[];
}

export interface MoveRequest {
  eventId: string;
  originalStart: string;
  start: string;
  end: string;
  scope?: MoveScope;
  confirmFixed?: boolean;
}

export interface MoveResult {
  item: CalendarItem;
  conflicts: CalendarItem[];
}

export interface Clash {
  first: CalendarItem;
  second: CalendarItem;
  overlapMinutes: number;
}

export type CalendarView = 'timeGridDay' | 'timeGridWeek' | 'dayGridMonth';

export interface CalendarPreferences {
  hiddenTypes: SourceType[];
  hiddenModules: string[];
  defaultView: CalendarView;
}

export interface CustomEvent {
  id: string;
  title: string;
  notes: string | null;
  location: string | null;
  start: string;
  end: string;
  allDay: boolean;
  category: CalendarCategory;
  color: string | null;
  recurrence: string | null;
  fixed: boolean;
}

export type CustomEventRequest = Omit<CustomEvent, 'id'>;

export const calendarApi = {
  events: (from: string, to: string, filtered = true) =>
    api<CalendarItem[]>('/api/calendar/events', { query: { from, to, filtered } }),
  move: (body: MoveRequest) => api<MoveResult>('/api/calendar/move', { method: 'POST', body }),
  check: (body: { start: string; end: string; ignoreId?: string }) =>
    api<CheckResult>('/api/calendar/conflicts/check', { method: 'POST', body }),
  conflicts: (from: string, to: string) => api<Clash[]>('/api/calendar/conflicts', { query: { from, to } }),
  freeSlots: (from: string, to: string, minMinutes = 30, buffer = 10) =>
    api<FreeSlot[]>('/api/calendar/free-slots', { query: { from, to, minMinutes, buffer } }),
  preferences: () => api<CalendarPreferences>('/api/calendar/preferences'),
  savePreferences: (body: Partial<CalendarPreferences>) =>
    api<CalendarPreferences>('/api/calendar/preferences', { method: 'PUT', body }),
  getCustom: (id: string) => api<CustomEvent>(`/api/calendar/custom/${id}`),
  createCustom: (body: CustomEventRequest) => api<CustomEvent>('/api/calendar/custom', { method: 'POST', body }),
  updateCustom: (id: string, body: CustomEventRequest) =>
    api<CustomEvent>(`/api/calendar/custom/${id}`, { method: 'PUT', body }),
  deleteCustom: (id: string, scope: MoveScope = 'ALL', occurrence?: string) =>
    api<void>(`/api/calendar/custom/${id}`, { method: 'DELETE', query: { scope, occurrence } }),
};
