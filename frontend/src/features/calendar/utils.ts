import type { EventInput } from '@fullcalendar/core';
import type { CalendarCategory, CalendarItem, SourceType } from './api';

export const CATEGORY_COLORS: Record<CalendarCategory, string> = {
  STUDY: '#6366f1',
  WORK: '#d97706',
  PERSONAL: '#e11d48',
  FINANCE: '#0d9488',
  OTHER: '#64748b',
};

export const CATEGORY_LABELS: Record<CalendarCategory, string> = {
  STUDY: 'Study',
  WORK: 'Work',
  PERSONAL: 'Personal',
  FINANCE: 'Money',
  OTHER: 'Other',
};

export const TYPE_LABELS: Record<SourceType, string> = {
  LECTURE: 'Lectures',
  EXAM: 'Exams',
  ASSIGNMENT: 'Assignment deadlines',
  STUDY_SESSION: 'Study sessions',
  MEETING: 'Meetings',
  SHIFT: 'Shifts',
  WORK_TASK: 'Work tasks',
  PERSONAL_TASK: 'To-dos',
  ROUTINE: 'Routines',
  BILL: 'Bills',
  INCOME: 'Income',
  CUSTOM: 'My events',
};

export const TYPES_BY_CATEGORY: Record<CalendarCategory, SourceType[]> = {
  STUDY: ['LECTURE', 'EXAM', 'ASSIGNMENT', 'STUDY_SESSION'],
  WORK: ['MEETING', 'SHIFT', 'WORK_TASK'],
  PERSONAL: ['PERSONAL_TASK', 'ROUTINE'],
  FINANCE: ['BILL', 'INCOME'],
  OTHER: ['CUSTOM'],
};

/** Lectures and shifts are weekly patterns: a move always changes the whole series. */
export function seriesOnly(type: SourceType): boolean {
  return type === 'LECTURE' || type === 'SHIFT';
}

/** The date an occurrence id refers to ("SHIFT:uuid@2026-12-18"), if any. */
export function occurrenceOf(id: string): string | undefined {
  const at = id.indexOf('@');
  return at < 0 ? undefined : id.slice(at + 1);
}

/** Maps a calendar item to a FullCalendar event: category colour, dashed border for deadlines, lock for fixed. */
export function toEventInput(item: CalendarItem): EventInput {
  const color = item.color ?? CATEGORY_COLORS[item.category];
  const deadline = !item.allDay && item.start === item.end;
  return {
    id: item.id,
    title: (item.fixed ? '\u{1F512} ' : '') + item.title,
    start: item.start,
    end: deadline ? undefined : item.end,
    allDay: item.allDay,
    backgroundColor: deadline ? 'transparent' : color,
    borderColor: color,
    textColor: deadline ? color : '#fff',
    editable: item.movable,
    durationEditable: item.movable && !deadline && !item.allDay,
    classNames: [`cal-${item.category.toLowerCase()}`, ...(deadline ? ['cal-deadline'] : [])],
    extendedProps: { item },
  };
}

export type RepeatFreq = 'NONE' | 'DAILY' | 'WEEKLY' | 'MONTHLY';
export const WEEKDAYS = ['MO', 'TU', 'WE', 'TH', 'FR', 'SA', 'SU'] as const;
export type Weekday = (typeof WEEKDAYS)[number];

export interface RepeatForm {
  freq: RepeatFreq;
  interval: number;
  days: Weekday[];
  /** 'never' | 'count' | 'until' */
  ends: 'never' | 'count' | 'until';
  count: number;
  until: string;
}

/** Builds the RRULE subset the backend understands (FREQ, INTERVAL, BYDAY, COUNT, UNTIL). */
export function buildRule(r: RepeatForm): string | null {
  if (r.freq === 'NONE') return null;
  const parts = [`FREQ=${r.freq}`];
  if (r.interval > 1) parts.push(`INTERVAL=${r.interval}`);
  if (r.freq === 'WEEKLY' && r.days.length > 0) parts.push(`BYDAY=${WEEKDAYS.filter((d) => r.days.includes(d)).join(',')}`);
  if (r.ends === 'count') parts.push(`COUNT=${r.count}`);
  if (r.ends === 'until' && r.until) parts.push(`UNTIL=${r.until}`);
  return parts.join(';');
}

export function parseRule(rule: string | null): RepeatForm {
  const form: RepeatForm = { freq: 'NONE', interval: 1, days: [], ends: 'never', count: 10, until: '' };
  if (!rule) return form;
  for (const part of rule.replace(/^RRULE:/i, '').split(';')) {
    const [k, v] = part.split('=');
    if (k === 'FREQ' && (v === 'DAILY' || v === 'WEEKLY' || v === 'MONTHLY')) form.freq = v;
    if (k === 'INTERVAL') form.interval = Number(v) || 1;
    if (k === 'BYDAY') form.days = v.split(',').filter((d): d is Weekday => (WEEKDAYS as readonly string[]).includes(d));
    if (k === 'COUNT') { form.ends = 'count'; form.count = Number(v) || 1; }
    if (k === 'UNTIL') { form.ends = 'until'; form.until = v.length === 8 ? `${v.slice(0, 4)}-${v.slice(4, 6)}-${v.slice(6)}` : v; }
  }
  return form;
}

const DAY_NAMES: Record<Weekday, string> = { MO: 'Mon', TU: 'Tue', WE: 'Wed', TH: 'Thu', FR: 'Fri', SA: 'Sat', SU: 'Sun' };

/** "Every 2 weeks on Mon, Wed - 6 times". */
export function describeRule(rule: string | null): string {
  if (!rule) return 'Does not repeat';
  const r = parseRule(rule);
  const unit = { DAILY: 'day', WEEKLY: 'week', MONTHLY: 'month', NONE: '' }[r.freq];
  let text = r.interval > 1 ? `Every ${r.interval} ${unit}s` : `Every ${unit}`;
  if (r.freq === 'WEEKLY' && r.days.length) text += ` on ${r.days.map((d) => DAY_NAMES[d]).join(', ')}`;
  if (r.ends === 'count') text += ` - ${r.count} times`;
  if (r.ends === 'until' && r.until) text += ` - until ${r.until}`;
  return text;
}

/** Short time range label in the user's locale, e.g. "Mon 21 Dec, 10:00 - 11:00". */
export function slotLabel(start: string, end: string): string {
  const s = new Date(start);
  const e = new Date(end);
  const day = s.toLocaleDateString(undefined, { weekday: 'short', day: 'numeric', month: 'short' });
  const t = (d: Date) => d.toLocaleTimeString(undefined, { hour: '2-digit', minute: '2-digit', hour12: false });
  return `${day}, ${t(s)} - ${t(e)}`;
}
