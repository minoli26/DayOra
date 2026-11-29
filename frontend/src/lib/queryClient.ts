import { QueryClient } from '@tanstack/react-query';
import { ApiError } from './api';

export const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 30_000,
      refetchOnWindowFocus: false,
      retry: (count, error) => !(error instanceof ApiError && error.status < 500) && count < 2,
    },
  },
});

/** Finance data changes affect balances, budgets and reports - invalidate them together. */
export const FINANCE_KEYS = ['transactions', 'wallets', 'budgets', 'reports', 'favourites', 'bills', 'notifications', 'goals'];

export function invalidateFinance() {
  return Promise.all(FINANCE_KEYS.map((k) => queryClient.invalidateQueries({ queryKey: [k] })));
}
