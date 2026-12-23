import { BookOpen, CheckCircle2, HeartPulse, Wallet, type LucideIcon } from 'lucide-react';
import { api } from '@/lib/api';

export type Dimension = 'FINANCIAL' | 'PRODUCTIVITY' | 'LEARNING' | 'WELLBEING';
export interface Part { name: string; value: number; weight: number }
export interface DimensionScore { dimension: Dimension; score: number | null; parts: Part[] }
export interface WeekInputs {
  weekStart: string; days: number; tasksDue: number; tasksOnTime: number; lateTasks: string[];
  plannedStudyMinutes: number; studiedMinutes: number; quizAverage: number | null; quizAttempts: number;
  lateNights: number; restDays: number; habitDone: number; habitTarget: number;
}
export interface WeekResult { weekStart: string; until: string; complete: boolean; score: number | null; dimensions: DimensionScore[]; inputs: WeekInputs }
export interface HistoryPoint { weekStart: string; score: number | null; financial: number | null; productivity: number | null; learning: number | null; wellbeing: number | null }
export interface Weights { financial: number; productivity: number; learning: number; wellbeing: number }
export interface Suggestion { dimension: Dimension; score: number; title: string; reason: string; action: string; link: string }
export interface BalanceOverview {
  current: WeekResult | null; lastWeek: WeekResult | null; change: number | null; history: HistoryPoint[];
  weights: Weights; weakest: Suggestion | null;
}

export const lifeBalanceKey = ['life-balance'] as const;

export const lifeBalanceApi = {
  overview: () => api<BalanceOverview>('/api/life-balance'),
  saveWeights: (w: Weights) => api<BalanceOverview>('/api/life-balance/weights', { method: 'PUT', body: w }),
};

export const DIMENSIONS: Record<Dimension, { label: string; key: keyof Weights; color: string; icon: LucideIcon; soft: string }> = {
  FINANCIAL: { label: 'Financial', key: 'financial', color: '#10b981', icon: Wallet, soft: 'bg-emerald-500/10 text-emerald-600 dark:text-emerald-400' },
  PRODUCTIVITY: { label: 'Productivity', key: 'productivity', color: '#0ea5e9', icon: CheckCircle2, soft: 'bg-sky-500/10 text-sky-600 dark:text-sky-400' },
  LEARNING: { label: 'Learning', key: 'learning', color: '#8b5cf6', icon: BookOpen, soft: 'bg-violet-500/10 text-violet-600 dark:text-violet-400' },
  WELLBEING: { label: 'Well-being', key: 'wellbeing', color: '#f43f5e', icon: HeartPulse, soft: 'bg-rose-500/10 text-rose-600 dark:text-rose-400' },
};

export const ORDER: Dimension[] = ['FINANCIAL', 'PRODUCTIVITY', 'LEARNING', 'WELLBEING'];

export const scoreLevel = (s: number) =>
  s >= 80 ? { label: 'Thriving', tone: 'success' as const }
    : s >= 65 ? { label: 'Well balanced', tone: 'brand' as const }
      : s >= 50 ? { label: 'A bit uneven', tone: 'warning' as const }
        : { label: 'Out of balance', tone: 'danger' as const };
