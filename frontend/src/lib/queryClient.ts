import { MutationCache, QueryClient } from '@tanstack/react-query';
import { ApiError } from './api';

/**
 * Views that combine data of several features. Almost every change can show up in one of them, so they are read again
 * after each change; a feature only has to refresh its own lists. Hidden pages are read when they are opened next.
 */
export const COMBINED_KEYS = ['today', 'calendar', 'insights', 'safe-to-spend', 'reports', 'budgets', 'goals', 'planner', 'progress',
  'life-balance', 'time-money', 'study', 'reminders'];

export function invalidateCombined(client: QueryClient) {
  COMBINED_KEYS.forEach((k) => void client.invalidateQueries({ queryKey: [k] }));
}

export const queryClient: QueryClient = new QueryClient({
  mutationCache: new MutationCache({ onSuccess: () => invalidateCombined(queryClient) }),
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
  'groups', 'personal', 'today', 'insights', 'safe-to-spend'];

export function invalidateFinance() {
  return Promise.all(FINANCE_KEYS.map((k) => queryClient.invalidateQueries({ queryKey: [k] })));
}
