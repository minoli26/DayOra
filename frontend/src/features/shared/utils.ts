import type { SplitType } from './api';

/**
 * Live check while entering a split: how much is still unassigned.
 * For AMOUNT it is rupees left to assign, for PERCENT the percentage left. 0 means the split is valid.
 */
export function splitRemainder(type: SplitType, total: number, values: number[]): number {
  const sum = values.reduce((s, v) => s + (Number.isFinite(v) ? v : 0), 0);
  const target = type === 'PERCENT' ? 100 : total;
  return Math.round((target - sum) * 100) / 100;
}

/** Equal share preview (the server assigns leftover cents to the first people). */
export function equalShare(total: number, people: number): number {
  if (people <= 0) return 0;
  return Math.floor((total / people) * 100) / 100;
}

/** "You are owed Rs. X", "You owe Rs. X", "Settled up". */
export function balanceText(balance: number): { text: string; tone: 'success' | 'danger' | 'neutral' } {
  if (balance > 0.009) return { text: 'You are owed', tone: 'success' };
  if (balance < -0.009) return { text: 'You owe', tone: 'danger' };
  return { text: 'Settled up', tone: 'neutral' };
}
