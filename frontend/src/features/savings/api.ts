import { api } from '@/lib/api';
import type { PresignedUpload } from '@/features/transactions/api';

export type GoalStatus = 'ON_TRACK' | 'BEHIND' | 'ACHIEVED';

export interface Goal {
  id: string;
  name: string;
  targetAmount: number;
  startDate: string;
  deadline: string;
  saved: number;
  remaining: number;
  percent: number;
  monthsLeft: number;
  requiredPerMonth: number;
  expectedByNow: number;
  status: GoalStatus;
  imageUrl: string | null;
  achievedAt: string | null;
}

export interface Contribution {
  id: string;
  amount: number;
  note: string | null;
  date: string;
  createdAt: string;
}

export const goalsApi = {
  list: () => api<Goal[]>('/api/goals'),
  create: (req: { name: string; targetAmount: number; deadline: string }) => api<Goal>('/api/goals', { method: 'POST', body: req }),
  update: (id: string, req: { name: string; targetAmount: number; deadline: string }) =>
    api<Goal>(`/api/goals/${id}`, { method: 'PUT', body: req }),
  remove: (id: string) => api<void>(`/api/goals/${id}`, { method: 'DELETE' }),
  contribute: (id: string, req: { kind: 'CONTRIBUTE' | 'WITHDRAW'; amount: number; note?: string }) =>
    api<Goal>(`/api/goals/${id}/contributions`, { method: 'POST', body: req }),
  history: (id: string) => api<Contribution[]>(`/api/goals/${id}/contributions`),
  imageUploadUrl: (id: string, file: File) =>
    api<PresignedUpload>(`/api/goals/${id}/image/upload-url`, {
      method: 'POST',
      body: { fileName: file.name, contentType: file.type, size: file.size },
    }),
  attachImage: (id: string, key: string) => api<Goal>(`/api/goals/${id}/image`, { method: 'PUT', body: { key } }),
};

export const STATUS_LABEL: Record<GoalStatus, string> = { ON_TRACK: 'On track', BEHIND: 'Behind', ACHIEVED: 'Achieved' };
export const STATUS_TONE: Record<GoalStatus, 'brand' | 'warning' | 'success'> = { ON_TRACK: 'brand', BEHIND: 'warning', ACHIEVED: 'success' };
