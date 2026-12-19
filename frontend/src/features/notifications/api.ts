import { api } from '@/lib/api';

export type Severity = 'INFO' | 'WARNING' | 'CRITICAL';

export interface AppNotification {
  id: string;
  type: string;
  severity: Severity;
  title: string;
  message: string;
  link: string | null;
  read: boolean;
  createdAt: string;
  /** REMINDER and ALARM notifications can be snoozed. */
  sourceType: string | null;
  sourceId: string | null;
}

export interface Reminder {
  id: string;
  itemId: string;
  title: string;
  offsetMinutes: number;
  eventAt: string;
  fireAt: string | null;
  snoozedUntil: string | null;
}

export type AlarmSound = 'CLASSIC' | 'CHIME' | 'DIGITAL' | 'GENTLE';

export interface AlarmRequest {
  label: string;
  /** HH:mm */
  time: string;
  /** 1 = Monday ... 7 = Sunday; empty = rings once. */
  days: number[];
  sound: AlarmSound;
  urgent: boolean;
  enabled: boolean;
}

export interface Alarm extends AlarmRequest {
  id: string;
  nextAt: string | null;
  snoozedUntil: string | null;
}

export interface TypePreference {
  type: string;
  label: string;
  description: string;
  enabled: boolean;
  push: boolean;
  email: boolean;
}

export interface NotificationPreferences {
  quietEnabled: boolean;
  quietFollowsSleep: boolean;
  quietStart: string;
  quietEnd: string;
  dailySummary: boolean;
  summaryTime: string;
  types: TypePreference[];
}

export const notificationApi = {
  list: (unreadOnly = false, limit = 20) => api<AppNotification[]>('/api/notifications', { query: { unreadOnly, limit } }),
  unreadCount: () => api<{ count: number }>('/api/notifications/unread-count'),
  markRead: (id: string) => api<void>(`/api/notifications/${id}/read`, { method: 'POST' }),
  markAllRead: () => api<void>('/api/notifications/read-all', { method: 'POST' }),

  reminders: (itemId?: string) => api<Reminder[]>('/api/reminders', { query: { itemId } }),
  saveReminders: (itemId: string, offsets: number[]) =>
    api<Reminder[]>('/api/reminders', { method: 'PUT', body: { itemId, offsets } }),
  snoozeReminder: (id: string, minutes: number) =>
    api<Reminder>(`/api/reminders/${id}/snooze`, { method: 'POST', body: { minutes } }),

  alarms: () => api<Alarm[]>('/api/alarms'),
  createAlarm: (body: AlarmRequest) => api<Alarm>('/api/alarms', { method: 'POST', body }),
  updateAlarm: (id: string, body: AlarmRequest) => api<Alarm>(`/api/alarms/${id}`, { method: 'PUT', body }),
  deleteAlarm: (id: string) => api<void>(`/api/alarms/${id}`, { method: 'DELETE' }),
  snoozeAlarm: (id: string, minutes: number) =>
    api<Alarm>(`/api/alarms/${id}/snooze`, { method: 'POST', body: { minutes } }),

  preferences: () => api<NotificationPreferences>('/api/notification-preferences'),
  savePreferences: (body: NotificationPreferences) =>
    api<NotificationPreferences>('/api/notification-preferences', { method: 'PUT', body }),
  pushKey: () => api<{ publicKey: string }>('/api/push/public-key'),
  subscribe: (body: { endpoint: string; p256dh: string; auth: string; device: string }) =>
    api<void>('/api/push/subscriptions', { method: 'POST', body }),
  unsubscribe: (endpoint: string) => api<void>('/api/push/subscriptions/remove', { method: 'POST', body: { endpoint } }),
  testPush: () => api<{ sent: number }>('/api/push/test', { method: 'POST' }),
};
