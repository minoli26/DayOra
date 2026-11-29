import { isoDate } from '@/lib/format';
import type { Category, DayTotal, Transaction, TransactionRequest } from './api';

export interface DayGroup {
  date: string;
  items: Transaction[];
  expense: number;
  income: number;
}

/** Groups a page of transactions by local day, newest first, with the full-day totals from the API. */
export function groupByDay(items: Transaction[], totals: DayTotal[] = []): DayGroup[] {
  const byDate = new Map<string, DayGroup>();
  for (const t of items) {
    const date = isoDate(new Date(t.occurredAt));
    if (!byDate.has(date)) {
      const total = totals.find((d) => d.date === date);
      byDate.set(date, { date, items: [], expense: Number(total?.expense ?? 0), income: Number(total?.income ?? 0) });
    }
    byDate.get(date)!.items.push(t);
  }
  return [...byDate.values()].sort((a, b) => b.date.localeCompare(a.date));
}

export interface CategoryOption {
  id: string;
  label: string;
  parentName: string | null;
  icon: string;
  color: string;
}

/**
 * Options a user can pick for an expense: sub-categories, and top-level categories without sub-categories
 * (a category that has sub-categories needs one of them - E02-01).
 */
export function selectableCategories(tree: Category[]): { group: string; options: CategoryOption[] }[] {
  return tree.map((parent) => ({
    group: parent.name,
    options: parent.children.length
      ? parent.children.map((c) => ({ id: c.id, label: c.name, parentName: parent.name, icon: c.icon, color: c.color }))
      : [{ id: parent.id, label: parent.name, parentName: null, icon: parent.icon, color: parent.color }],
  }));
}

export function findCategory(tree: Category[], id: string | null | undefined): Category | undefined {
  if (!id) return undefined;
  for (const p of tree) {
    if (p.id === id) return p;
    const c = p.children.find((x) => x.id === id);
    if (c) return c;
  }
  return undefined;
}

/** Client-side validation that mirrors the API rules. Returns field -> message. */
export function validateTransaction(req: Partial<TransactionRequest>): Record<string, string> {
  const errors: Record<string, string> = {};
  if (!req.amount || Number(req.amount) <= 0) errors.amount = 'Enter an amount greater than 0';
  if (req.type === 'EXPENSE' && !req.categoryId) errors.categoryId = 'Choose a category';
  if (req.type === 'INCOME' && !req.incomeType) errors.incomeType = 'Choose the income type';
  if (req.type === 'TRANSFER') {
    if (!req.toWalletId) errors.toWalletId = 'Choose the wallet to move money to';
    else if (req.toWalletId === req.walletId) errors.toWalletId = 'Choose a different wallet';
  }
  return errors;
}

export const INCOME_LABELS: Record<string, string> = {
  ALLOWANCE: 'Allowance',
  SALARY: 'Salary',
  PART_TIME: 'Part-time pay',
  SCHOLARSHIP: 'Scholarship',
  OTHER: 'Other income',
};

export const PAYMENT_LABELS: Record<string, string> = {
  CASH: 'Cash',
  CARD: 'Card',
  BANK_TRANSFER: 'Bank transfer',
  EWALLET: 'e-Wallet',
  OTHER: 'Other',
};
