import { formatDate, formatLKR } from '@/lib/format';
import type { Severity } from './api';

export const TYPE_LABELS: Record<string, string> = {
  BUDGET: 'Budgets',
  PAYMENT: 'Payments',
  DEADLINE: 'Deadlines',
  CASHFLOW: 'Cash flow',
  SPENDING: 'Spending',
  SUBSCRIPTION: 'Subscriptions',
};

export const typeLabel = (type: string) => TYPE_LABELS[type] ?? type.charAt(0) + type.slice(1).toLowerCase();

export const SEVERITIES: { value: Severity; label: string; hint: string; tone: 'neutral' | 'warning' | 'danger' }[] = [
  { value: 'CRITICAL', label: 'Act now', hint: 'Do these first, they cost you money or marks', tone: 'danger' },
  { value: 'WARNING', label: 'Needs attention', hint: 'Deal with these in the next few days', tone: 'warning' },
  { value: 'INFO', label: 'Good to know', hint: 'Nothing is wrong, just useful', tone: 'neutral' },
];

const MONEY = new Set(['available', 'spent', 'remaining', 'over', 'dailyLimit', 'normalDaily', 'recoveryLimit', 'amount', 'balance',
  'reserved', 'free', 'missing', 'median', 'limit', 'shortBy', 'safePerDay', 'average', 'suggestedBudget', 'firstWeek', 'lastWeek', 'increase', 'upperLimit']);
const LABELS: Record<string, string> = {
  percentUsed: 'Used', daysLeft: 'Days left', dailyLimit: 'Suggested daily limit', normalDaily: 'Usual daily amount',
  recoveryLimit: 'Suggested daily limit', periodEnd: 'Ends on', daysUntilDue: 'Days until due', dueDate: 'Due on',
  missing: 'Short by', shortBy: 'Short by', free: 'Not reserved yet', reserved: 'Reserved for other bills',
  firstTitle: 'First', firstDue: 'First one due', count: 'Number', titles: 'Items', zScore: 'Standard deviations above average', samples: 'Compared with',
  chance: 'Probability by chance', path: 'Weeks', increasePercent: 'Increase in percent', sharePercent: 'Share', expectedPercent: 'Expected by chance',
};

/** The stored data of an insight as label/value pairs: ids and switches are left out. */
export function snapshotRows(snapshot: Record<string, unknown>): { label: string; value: string }[] {
  return Object.entries(snapshot)
    .filter(([key, v]) => v !== null && typeof v !== 'object' && typeof v !== 'boolean' && !/Id$/.test(key))
    .map(([key, v]) => ({
      label: LABELS[key] ?? key.replace(/([A-Z])/g, ' $1').replace(/^./, (c) => c.toUpperCase()).replace(/ ([A-Z])/g, (_, c: string) => ` ${c.toLowerCase()}`),
      value: MONEY.has(key) ? formatLKR(v as number)
        : /percent/i.test(key) ? `${String(v)}%`
        : typeof v === 'string' && /^\d{4}-\d{2}-\d{2}$/.test(v) ? formatDate(v)
        : typeof v === 'number' && v > 0 && v < 0.01 ? 'under 1%'
        : String(v),
    }));
}
