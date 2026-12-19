import { api } from '@/lib/api';
import { announceExpense, type IncomeType, type PaymentMethod, type Transaction, type TransactionRequest } from '@/features/transactions/api';

export type EntrySource = 'TEXT' | 'VOICE' | 'RECEIPT';
export type EntryParser = 'RULES' | 'AI' | 'RECEIPT';

export interface CategoryGuess {
  categoryId: string;
  name: string;
  parentName: string | null;
  confidence: number;
}

export interface Suggestion {
  text: string;
  source: EntrySource;
  parser: EntryParser;
  type: 'EXPENSE' | 'INCOME';
  amount: number | null;
  occurredAt: string;
  merchant: string | null;
  paymentMethod: PaymentMethod;
  incomeType: IncomeType | null;
  note: string | null;
  category: CategoryGuess | null;
  alternatives: CategoryGuess[];
  warnings: string[];
  ocrText: string | null;
}

export interface SmartEntryStatus {
  aiEnabled: boolean;
  ocrEnabled: boolean;
  trainingSamples: number;
  corrections: number;
}

export const smartEntryApi = {
  status: () => api<SmartEntryStatus>('/api/smart-entry/status'),
  parse: (text: string, source: EntrySource) =>
    api<Suggestion>('/api/smart-entry/parse', { method: 'POST', body: { text, source } }),
  receipt: (file: File) => {
    const form = new FormData();
    form.append('file', file);
    return api<Suggestion>('/api/smart-entry/receipt', { method: 'POST', body: form });
  },
  confirm: (req: { text: string; source: EntrySource; predictedCategoryId: string | null; transaction: TransactionRequest }) =>
    api<Transaction>('/api/smart-entry/confirm', { method: 'POST', body: req }).then(announceExpense),
};

export const PARSER_LABEL: Record<EntryParser, string> = { RULES: 'Read by rules', AI: 'Read with AI', RECEIPT: 'Read from receipt' };

export const PAYMENT_LABEL: Record<PaymentMethod, string> = {
  CASH: 'Cash', CARD: 'Card', BANK_TRANSFER: 'Bank transfer', EWALLET: 'eZ Cash / e-wallet', OTHER: 'Other',
};

export const INCOME_LABEL: Record<IncomeType, string> = {
  ALLOWANCE: 'Allowance', SALARY: 'Salary', PART_TIME: 'Part-time work', SCHOLARSHIP: 'Scholarship', OTHER: 'Other',
};

/** 0.83 -> "83%". */
export const confidenceText = (c: number) => `${Math.round(c * 100)}%`;

/** How sure the classifier was, for the badge colour. */
export const confidenceTone = (c: number): 'success' | 'warning' | 'danger' => (c >= 0.6 ? 'success' : c >= 0.35 ? 'warning' : 'danger');
