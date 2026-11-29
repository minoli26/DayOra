import type { Bill, RecurringItem } from './api';

const WEEKDAYS = ['Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday', 'Sunday'];
const MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];

export function ordinal(n: number): string {
  const s = ['th', 'st', 'nd', 'rd'];
  const v = n % 100;
  return n + (s[(v - 20) % 10] || s[v] || s[0]);
}

/** "Every month on the 5th", "Every Sunday", "Every year on 28 Feb". */
export function scheduleLabel(item: Pick<RecurringItem, 'frequency' | 'dueDay' | 'dueMonth'>): string {
  switch (item.frequency) {
    case 'WEEKLY':
      return `Every ${WEEKDAYS[item.dueDay - 1] ?? 'week'}`;
    case 'MONTHLY':
      return `Every month on the ${ordinal(item.dueDay)}`;
    case 'YEARLY':
      return `Every year on ${item.dueDay} ${MONTHS[(item.dueMonth ?? 1) - 1]}`;
  }
}

/** "Due today", "Due tomorrow", "Due in 3 days", "2 days overdue". */
export function dueLabel(bill: Pick<Bill, 'daysUntilDue' | 'direction'>): string {
  const d = bill.daysUntilDue;
  const word = bill.direction === 'INCOME' ? 'Expected' : 'Due';
  if (d < 0) return `${-d} day${d === -1 ? '' : 's'} ${bill.direction === 'INCOME' ? 'late' : 'overdue'}`;
  if (d === 0) return `${word} today`;
  if (d === 1) return `${word} tomorrow`;
  return `${word} in ${d} days`;
}

export function statusTone(status: Bill['displayStatus']): 'neutral' | 'brand' | 'success' | 'warning' | 'danger' {
  switch (status) {
    case 'OVERDUE':
    case 'LATE':
      return 'danger';
    case 'PAID':
    case 'RECEIVED':
      return 'success';
    case 'SKIPPED':
      return 'neutral';
    default:
      return 'warning';
  }
}
