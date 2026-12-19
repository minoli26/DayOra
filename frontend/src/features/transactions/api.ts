import { api } from '@/lib/api';

export type TxType = 'EXPENSE' | 'INCOME' | 'TRANSFER';
export type PaymentMethod = 'CASH' | 'CARD' | 'BANK_TRANSFER' | 'EWALLET' | 'OTHER';
export type IncomeType = 'ALLOWANCE' | 'SALARY' | 'PART_TIME' | 'SCHOLARSHIP' | 'OTHER';
export type WalletType = 'CASH' | 'BANK' | 'EWALLET' | 'CREDIT_CARD' | 'SAVINGS';

export interface Transaction {
  id: string;
  type: TxType;
  amount: number;
  walletId: string;
  walletName: string | null;
  toWalletId: string | null;
  toWalletName: string | null;
  categoryId: string | null;
  categoryName: string | null;
  parentCategoryName: string | null;
  categoryIcon: string | null;
  categoryColor: string | null;
  paymentMethod: PaymentMethod;
  incomeType: IncomeType | null;
  occurredAt: string;
  note: string | null;
  merchant: string | null;
  hasReceipt: boolean;
  receiptUrl: string | null;
}

export interface TransactionRequest {
  type: TxType;
  amount: number;
  walletId?: string | null;
  toWalletId?: string | null;
  categoryId?: string | null;
  paymentMethod?: PaymentMethod;
  incomeType?: IncomeType | null;
  occurredAt?: string;
  note?: string;
  merchant?: string;
}

export interface TransactionFilter {
  from?: string;
  to?: string;
  categoryId?: string;
  type?: TxType | '';
  walletId?: string;
  minAmount?: string;
  maxAmount?: string;
  q?: string;
}

export interface DayTotal {
  date: string;
  expense: number;
  income: number;
}

export interface TransactionPage {
  items: Transaction[];
  page: number;
  size: number;
  totalItems: number;
  totalPages: number;
  dailyTotals: DayTotal[];
}

export interface Category {
  id: string;
  parentId: string | null;
  name: string;
  icon: string;
  color: string;
  hidden: boolean;
  system: boolean;
  children: Category[];
}

export interface Wallet {
  id: string;
  name: string;
  type: WalletType;
  openingBalance: number;
  balance: number;
  archived: boolean;
}

export interface WalletSummary {
  totalBalance: number;
  wallets: Wallet[];
}

export interface Favourite {
  id: string;
  label: string;
  amount: number;
  categoryId: string;
  categoryName: string | null;
  categoryIcon: string | null;
  categoryColor: string | null;
  walletId: string | null;
  paymentMethod: PaymentMethod;
  note: string | null;
  useCount: number;
}

export interface FavouriteSuggestion {
  label: string;
  amount: number;
  categoryId: string;
  categoryName: string;
  timesUsed: number;
}

export interface PresignedUpload {
  key: string;
  url: string;
  method: string;
  headers: Record<string, string>;
  expiresAt: string;
}

/** Fired on the window after an expense was saved, so other features can react, e.g. show the new daily limit. */
export const EXPENSE_ADDED = 'dayora:expense-added';

export function announceExpense(tx: Transaction): Transaction {
  if (tx?.type === 'EXPENSE') window.dispatchEvent(new CustomEvent(EXPENSE_ADDED, { detail: tx }));
  return tx;
}

export const txApi = {
  search: (filter: TransactionFilter, page = 0, size = 30) =>
    api<TransactionPage>('/api/transactions', { query: { ...filter, page, size } }),
  create: (req: TransactionRequest) =>
    api<Transaction>('/api/transactions', { method: 'POST', body: req }).then(announceExpense),
  update: (id: string, req: TransactionRequest) => api<Transaction>(`/api/transactions/${id}`, { method: 'PUT', body: req }),
  remove: (id: string) => api<void>(`/api/transactions/${id}`, { method: 'DELETE' }),
  get: (id: string) => api<Transaction>(`/api/transactions/${id}`),
  summary: (from: string, to: string) =>
    api<{ expense: number; income: number }>('/api/transactions/summary', { query: { from, to } }),
  receiptUploadUrl: (id: string, file: File) =>
    api<PresignedUpload>(`/api/transactions/${id}/receipt/upload-url`, {
      method: 'POST',
      body: { fileName: file.name, contentType: file.type, size: file.size },
    }),
  attachReceipt: (id: string, key: string) => api<Transaction>(`/api/transactions/${id}/receipt`, { method: 'PUT', body: { key } }),
  removeReceipt: (id: string) => api<Transaction>(`/api/transactions/${id}/receipt`, { method: 'DELETE' }),

  categories: (includeHidden = false) => api<Category[]>('/api/categories', { query: { includeHidden } }),
  createCategory: (req: { name: string; parentId?: string | null; icon?: string; color?: string }) =>
    api<Category>('/api/categories', { method: 'POST', body: req }),
  updateCategory: (id: string, req: { name?: string; icon?: string; color?: string; hidden?: boolean }) =>
    api<Category>(`/api/categories/${id}`, { method: 'PATCH', body: req }),
  deleteCategory: (id: string) => api<void>(`/api/categories/${id}`, { method: 'DELETE' }),

  wallets: () => api<WalletSummary>('/api/wallets'),
  createWallet: (req: { name: string; type: WalletType; openingBalance: number }) =>
    api<Wallet>('/api/wallets', { method: 'POST', body: req }),
  updateWallet: (id: string, req: { name?: string; type?: WalletType; archived?: boolean }) =>
    api<Wallet>(`/api/wallets/${id}`, { method: 'PATCH', body: req }),
  /** Only for wallets with no transactions; used ones are archived instead. */
  deleteWallet: (id: string) => api<void>(`/api/wallets/${id}`, { method: 'DELETE' }),
  transfer: (req: { fromWalletId: string; toWalletId: string; amount: number; note?: string }) =>
    api<Transaction>('/api/wallets/transfer', { method: 'POST', body: req }),

  favourites: () => api<Favourite[]>('/api/favourites'),
  suggestions: () => api<FavouriteSuggestion[]>('/api/favourites/suggestions'),
  createFavourite: (req: { label: string; amount: number; categoryId: string; walletId?: string | null; note?: string }) =>
    api<Favourite>('/api/favourites', { method: 'POST', body: req }),
  favouriteFromTransaction: (transactionId: string) =>
    api<Favourite>(`/api/favourites/from-transaction/${transactionId}`, { method: 'POST' }),
  useFavourite: (id: string) => api<Transaction>(`/api/favourites/${id}/use`, { method: 'POST' }).then(announceExpense),
  deleteFavourite: (id: string) => api<void>(`/api/favourites/${id}`, { method: 'DELETE' }),
};
