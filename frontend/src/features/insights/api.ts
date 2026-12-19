import { api } from '@/lib/api';
import type { Commitment } from '@/features/today/api';

export type Severity = 'INFO' | 'WARNING' | 'CRITICAL';
export type InsightStatus = 'NEW' | 'SEEN' | 'DISMISSED' | 'ACTED';

/** One piece of advice with the reason and the data behind it (E21-01). */
export interface Insight {
  id: string;
  ruleCode: string;
  type: string;
  severity: Severity;
  title: string;
  message: string;
  reason: string;
  snapshot: Record<string, unknown>;
  actionKind: string | null;
  actionLabel: string | null;
  actionLink: string | null;
  /** The action does something; otherwise it only opens `actionLink`. */
  actionRuns: boolean;
  status: InsightStatus;
  useful: boolean | null;
  resolved: boolean;
  rank: number;
  createdAt: string;
}

export interface InsightRule {
  code: string;
  type: string;
  name: string;
  description: string;
  enabled: boolean;
  /** 0 - 2, learned from feedback; 1 = neutral. */
  usefulness: number;
}

export interface RankedCommitment {
  rank: number;
  score: number;
  item: Commitment;
  overdue: boolean;
  reason: string;
}

export interface Reservation {
  billId: string;
  name: string;
  dueDate: string;
  billAmount: number;
  reserved: number;
}

export const insightApi = {
  list: (filter: { type?: string; severity?: string; history?: boolean } = {}) =>
    api<Insight[]>('/api/insights', { query: filter }),
  seen: () => api<void>('/api/insights/seen', { method: 'POST' }),
  dismiss: (id: string, dismissed: boolean) =>
    api<Insight>(`/api/insights/${id}/dismiss`, { method: 'POST', body: { dismissed } }),
  feedback: (id: string, useful: boolean | null) =>
    api<Insight>(`/api/insights/${id}/feedback`, { method: 'POST', body: { useful } }),
  act: (id: string) => api<Insight>(`/api/insights/${id}/act`, { method: 'POST' }),
  priorities: () => api<RankedCommitment[]>('/api/insights/priorities'),
  rules: () => api<InsightRule[]>('/api/insight-rules'),
  setRule: (code: string, enabled: boolean) =>
    api<InsightRule>(`/api/insight-rules/${code}`, { method: 'PUT', body: { enabled } }),
  reservations: () => api<Reservation[]>('/api/bill-reservations'),
  release: (billId: string) => api<void>(`/api/bill-reservations/${billId}`, { method: 'DELETE' }),
};
