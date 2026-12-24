import { MutationObserver } from '@tanstack/react-query';
import { COMBINED_KEYS, queryClient } from './queryClient';

describe('refresh after a change', () => {
  afterEach(() => queryClient.clear());

  it('marks every combined view as out of date after a successful change, and nothing after a failed one', async () => {
    COMBINED_KEYS.forEach((k) => queryClient.setQueryData([k, 'x'], 1));
    queryClient.setQueryData(['categories'], 1);
    const stale = (k: string) => queryClient.getQueryCache().findAll({ queryKey: [k] })[0].state.isInvalidated;

    await new MutationObserver(queryClient, { mutationFn: () => Promise.reject(new Error('no')) }).mutate().catch(() => undefined);
    expect(COMBINED_KEYS.some(stale)).toBe(false);

    await new MutationObserver(queryClient, { mutationFn: () => Promise.resolve(1) }).mutate();
    expect(COMBINED_KEYS.every(stale)).toBe(true);
    expect(stale('categories')).toBe(false);
  });
});
