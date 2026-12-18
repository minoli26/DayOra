import { api } from '@/lib/api';

export type PersonalCategory = 'HOME' | 'HEALTH' | 'ERRANDS' | 'SOCIAL' | 'FAMILY' | 'OTHER';
export type TaskView = 'today' | 'week' | 'all' | 'done';

export interface PersonalTask {
  id: string; title: string; notes: string | null; category: PersonalCategory; dueDate: string | null; dueTime: string | null;
  reminderMinutes: number | null; estimateMinutes: number | null; done: boolean; completedAt: string | null; overdue: boolean;
}
export interface PersonalTaskRequest {
  title: string; notes?: string; category: PersonalCategory; dueDate?: string | null; dueTime?: string | null; reminderMinutes?: number | null; estimateMinutes?: number | null;
}
export interface TaskStats {
  pending: number; overdue: number; doneToday: number; doneThisWeek: number; completionRate: number;
  days: { date: string; completed: number; added: number }[];
}

export type TimeOfDay = 'MORNING' | 'AFTERNOON' | 'EVENING';
export interface Routine { id: string; name: string; timeOfDay: TimeOfDay; days: number[]; durationMinutes: number; steps: { id: string; title: string }[]; active: boolean; completionRate: number }
export interface RoutineRequest { name: string; timeOfDay: TimeOfDay; days: number[]; steps: string[]; durationMinutes: number; active: boolean }
export interface RoutineInstance {
  id: string; routineId: string; name: string; timeOfDay: TimeOfDay; date: string; done: boolean; progress: number;
  steps: { id: string; title: string; done: boolean }[];
}

export interface Habit {
  id: string; name: string; color: string; targetPerWeek: number; currentStreak: number; bestStreak: number;
  doneToday: boolean; thisWeek: number; checkins: string[]; archived: boolean;
}
export interface HabitRequest { name: string; color: string; targetPerWeek: number }

export type ShoppingKind = 'GROCERY' | 'HOUSEHOLD' | 'PERSONAL_CARE' | 'STATIONERY' | 'OTHER';
export interface ShoppingItem {
  id: string; name: string; quantity: string | null; kind: ShoppingKind; estimatedPrice: number | null; bought: boolean;
  boughtAt: string | null; price: number | null; transactionId: string | null; categoryName: string | null;
}
export interface ShoppingRequest { name: string; quantity?: string; kind: ShoppingKind; estimatedPrice?: number | null }

export interface PersonalList { id: string; name: string; icon: string; itemCount: number; openCount: number }
export interface ListRequest { name: string; icon: string }
export interface ListItem { id: string; listId: string; text: string; note: string | null; done: boolean }

export const personalApi = {
  tasks: (view: TaskView) => api<PersonalTask[]>('/api/personal-tasks', { query: { view } }),
  createTask: (req: PersonalTaskRequest) => api<PersonalTask>('/api/personal-tasks', { method: 'POST', body: req }),
  updateTask: (id: string, req: PersonalTaskRequest) => api<PersonalTask>(`/api/personal-tasks/${id}`, { method: 'PUT', body: req }),
  removeTask: (id: string) => api<void>(`/api/personal-tasks/${id}`, { method: 'DELETE' }),
  setDone: (id: string, done: boolean) => api<PersonalTask>(`/api/personal-tasks/${id}/done`, { method: 'POST', body: { done } }),
  stats: (days = 14) => api<TaskStats>('/api/personal-tasks/stats', { query: { days } }),

  routines: () => api<Routine[]>('/api/routines'),
  createRoutine: (req: RoutineRequest) => api<Routine>('/api/routines', { method: 'POST', body: req }),
  updateRoutine: (id: string, req: RoutineRequest) => api<Routine>(`/api/routines/${id}`, { method: 'PUT', body: req }),
  removeRoutine: (id: string) => api<void>(`/api/routines/${id}`, { method: 'DELETE' }),
  today: (date?: string) => api<RoutineInstance[]>('/api/routines/today', { query: { date } }),
  checkStep: (instanceId: string, stepId: string, done: boolean) => api<RoutineInstance>(`/api/routine-instances/${instanceId}/steps/${stepId}`, { method: 'POST', body: { done } }),

  habits: () => api<Habit[]>('/api/habits'),
  createHabit: (req: HabitRequest) => api<Habit>('/api/habits', { method: 'POST', body: req }),
  updateHabit: (id: string, req: HabitRequest) => api<Habit>(`/api/habits/${id}`, { method: 'PUT', body: req }),
  removeHabit: (id: string) => api<void>(`/api/habits/${id}`, { method: 'DELETE' }),
  check: (id: string, date: string, done: boolean) => api<Habit>(`/api/habits/${id}/check`, { method: 'POST', body: { date, done } }),

  shopping: () => api<ShoppingItem[]>('/api/shopping-items'),
  addItem: (req: ShoppingRequest) => api<ShoppingItem>('/api/shopping-items', { method: 'POST', body: req }),
  updateItem: (id: string, req: ShoppingRequest) => api<ShoppingItem>(`/api/shopping-items/${id}`, { method: 'PUT', body: req }),
  removeItem: (id: string) => api<void>(`/api/shopping-items/${id}`, { method: 'DELETE' }),
  buy: (id: string, req: { price: number | null; recordExpense: boolean }) => api<ShoppingItem>(`/api/shopping-items/${id}/buy`, { method: 'POST', body: req }),
  unbuy: (id: string) => api<ShoppingItem>(`/api/shopping-items/${id}/unbuy`, { method: 'POST' }),
  clearBought: () => api<void>('/api/shopping-items/bought', { method: 'DELETE' }),

  lists: () => api<PersonalList[]>('/api/lists'),
  list: (id: string) => api<PersonalList>(`/api/lists/${id}`),
  createList: (req: ListRequest) => api<PersonalList>('/api/lists', { method: 'POST', body: req }),
  updateList: (id: string, req: ListRequest) => api<PersonalList>(`/api/lists/${id}`, { method: 'PUT', body: req }),
  removeList: (id: string) => api<void>(`/api/lists/${id}`, { method: 'DELETE' }),
  listItems: (id: string) => api<ListItem[]>(`/api/lists/${id}/items`),
  addListItem: (id: string, text: string) => api<ListItem>(`/api/lists/${id}/items`, { method: 'POST', body: { text } }),
  updateListItem: (id: string, itemId: string, patch: { text?: string; note?: string; done?: boolean }) =>
    api<ListItem>(`/api/lists/${id}/items/${itemId}`, { method: 'PUT', body: patch }),
  removeListItem: (id: string, itemId: string) => api<void>(`/api/lists/${id}/items/${itemId}`, { method: 'DELETE' }),
  clearDoneItems: (id: string) => api<void>(`/api/lists/${id}/items/done`, { method: 'DELETE' }),
};

export const CATEGORY_LABEL: Record<PersonalCategory, string> = { HOME: 'Home', HEALTH: 'Health', ERRANDS: 'Errands', SOCIAL: 'Social', FAMILY: 'Family', OTHER: 'Other' };
export const TIME_LABEL: Record<TimeOfDay, string> = { MORNING: 'Morning', AFTERNOON: 'Afternoon', EVENING: 'Evening' };
export const KIND_LABEL: Record<ShoppingKind, string> = { GROCERY: 'Groceries (Food)', HOUSEHOLD: 'Household', PERSONAL_CARE: 'Personal care', STATIONERY: 'Stationery', OTHER: 'Other' };
export const DAY_NAMES = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'];
export const HABIT_COLORS = ['#10b981', '#0ea5e9', '#6366f1', '#f59e0b', '#ec4899', '#ef4444'];

/** Days in a row ending today (or yesterday, so a streak is not lost before today's check-in). */
export function streak(checkins: string[], today: string): number {
  const set = new Set(checkins);
  const d = new Date(`${today}T00:00:00`);
  if (!set.has(today)) d.setDate(d.getDate() - 1);
  let n = 0;
  for (;;) {
    const key = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
    if (!set.has(key)) return n;
    n++;
    d.setDate(d.getDate() - 1);
  }
}

