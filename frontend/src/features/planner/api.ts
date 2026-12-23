import { api } from '@/lib/api';

export type StudyWindow = 'MORNING' | 'AFTERNOON' | 'EVENING' | 'NIGHT';
export type ItemKind = 'ASSIGNMENT' | 'EXAM';
export type BlockStatus = 'PROPOSED' | 'ACCEPTED' | 'MISSED';
export type RiskLevel = 'LOW' | 'MEDIUM' | 'HIGH';

export interface PlannerSettings {
  windows: StudyWindow[];
  maxMinutesPerDay: number;
  blockMinutes: number;
  breakMinutes: number;
  horizonDays: number;
  includeWeekends: boolean;
  autoReplan: boolean;
  lastReplanAt?: string | null;
  lastReplanReason?: string | null;
}

export interface PlanBlock {
  id: string;
  itemType: ItemKind;
  itemId: string;
  moduleId: string;
  moduleCode: string | null;
  color: string | null;
  title: string;
  start: string;
  end: string;
  minutes: number;
  status: BlockStatus;
  locked: boolean;
  sessionId: string | null;
  priority: number;
  penalty: number;
  reason: string | null;
}

export interface PriorityBreakdown { urgency: number; weight: number; effort: number; difficulty: number; score: number; daysLeft: number }
export interface RiskResult { unplannedMinutes: number; freeMinutes: number; usableMinutes: number; risk: number; level: RiskLevel; extraBlocks: number }

export interface PlanItem {
  kind: ItemKind;
  id: string;
  moduleId: string;
  moduleCode: string;
  color: string | null;
  title: string;
  deadline: string;
  effortHours: number;
  progress: number;
  remainingMinutes: number;
  acceptedMinutes: number;
  proposedMinutes: number;
  unplannedMinutes: number;
  priority: PriorityBreakdown;
  risk: RiskResult;
}

export interface BusyItem { title: string; start: string; end: string; sourceType: string }

export interface PlanView {
  settings: PlannerSettings;
  from: string;
  to: string;
  blocks: PlanBlock[];
  items: PlanItem[];
  busy: BusyItem[];
  proposedMinutes: number;
  acceptedMinutes: number;
  missedBlocks: number;
}

export interface AcceptResult { accepted: number; skipped: number; problems: string[] }
export interface ReplanResult { missed: number; moved: number; added: number; accepted: boolean; summary: string }

export const plannerKey = ['planner'] as const;

export const plannerApi = {
  view: () => api<PlanView>('/api/planner'),
  generate: () => api<PlanView>('/api/planner/generate', { method: 'POST' }),
  replan: () => api<ReplanResult>('/api/planner/replan', { method: 'POST' }),
  accept: (ids?: string[]) => api<AcceptResult>('/api/planner/accept', { method: 'POST', body: { ids: ids ?? [] } }),
  move: (id: string, start: string) => api<PlanBlock>(`/api/planner/blocks/${id}`, { method: 'PUT', body: { start } }),
  lock: (id: string, locked: boolean) => api<PlanBlock>(`/api/planner/blocks/${id}/lock`, { method: 'PUT', query: { locked } }),
  remove: (id: string) => api<void>(`/api/planner/blocks/${id}`, { method: 'DELETE' }),
  add: (req: { kind: ItemKind; itemId: string; start: string; minutes: number }) => api<PlanBlock>('/api/planner/blocks', { method: 'POST', body: req }),
  saveSettings: (s: Omit<PlannerSettings, 'lastReplanAt' | 'lastReplanReason'>) => api<PlannerSettings>('/api/planner/settings', { method: 'PUT', body: s }),
};

export const WINDOW_LABEL: Record<StudyWindow, string> = {
  MORNING: 'Morning · 6-12',
  AFTERNOON: 'Afternoon · 12-17',
  EVENING: 'Evening · 17-21',
  NIGHT: 'Night · after 21',
};

export const RISK_TONE: Record<RiskLevel, 'success' | 'warning' | 'danger'> = { LOW: 'success', MEDIUM: 'warning', HIGH: 'danger' };
export const RISK_LABEL: Record<RiskLevel, string> = { LOW: 'On track', MEDIUM: 'Tight', HIGH: 'At risk' };

export const hours = (minutes: number) => {
  const h = minutes / 60;
  return `${Number.isInteger(h) ? h : h.toFixed(1)} h`;
};

export const daysLeftText = (days: number) => (days < 1 ? 'due today' : `${Math.floor(days)} ${Math.floor(days) === 1 ? 'day' : 'days'} left`);

/** "Work on: Design report" -> "Design report"; the icon already says assignment or exam. */
export const shortTitle = (title: string) => title.replace(/^(Work on|Revise): /, '');
