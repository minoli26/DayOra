import { QueryClient } from '@tanstack/react-query';
import { ApiError } from './api';

export const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 30_000,
      refetchOnWindowFocus: false,
      // status 0 means the server was not reached, which a second try may fix
      retry: (count, error) => !(error instanceof ApiError && error.status > 0 && error.status < 500) && navigator.onLine && count < 2,
      // always run: the offline feature (E28) answers from stored data
      networkMode: 'always',
    },
    mutations: { networkMode: 'always' },
  },
});

/** Finance data changes affect balances, budgets and reports - invalidate them together. */
export const FINANCE_KEYS = ['transactions', 'wallets', 'budgets', 'reports', 'favourites', 'bills', 'recurring', 'notifications', 'goals',
  'today', 'insights', 'safe-to-spend'];

export function invalidateFinance() {
  return Promise.all(FINANCE_KEYS.map((k) => queryClient.invalidateQueries({ queryKey: [k] })));
}
