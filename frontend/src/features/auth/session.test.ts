import { queryClient } from '@/lib/queryClient';
import { useAuthStore, type SessionUser } from '@/stores/authStore';
import { mockFetch } from '@/test/utils';
import { followSession, logout, refreshSession } from './session';

const nimal: SessionUser = { id: 'u1', name: 'Nimal', email: 'n@test.lk', role: 'USER' };
const KEY = 'dayora-auth';

/** What another tab does: it changes the shared storage, not this tab's memory. */
function otherTab(change: Record<string, unknown>) {
  const stored = JSON.parse(localStorage.getItem(KEY)!) as { state: object; version: number };
  localStorage.setItem(KEY, JSON.stringify({ ...stored, state: { ...stored.state, ...change } }));
}

describe('one session in several tabs', () => {
  beforeEach(() => {
    queryClient.clear();
    useAuthStore.getState().setSession({ accessToken: 'a1', refreshToken: 'r1', expiresIn: 900, user: nimal });
  });
  afterEach(() => {
    vi.restoreAllMocks();
    useAuthStore.getState().clear();
  });

  it('uses the tokens another tab already fetched instead of the used refresh token', async () => {
    const spy = mockFetch(() => [401, { code: 'INVALID_REFRESH_TOKEN', message: 'Session expired', status: 401 }]);
    otherTab({ accessToken: 'a2', refreshToken: 'r2' });
    await expect(refreshSession()).resolves.toBe(true);
    expect(spy).not.toHaveBeenCalled();
    expect(useAuthStore.getState().accessToken).toBe('a2');
  });

  it('does not refresh after another tab logged out', async () => {
    const spy = mockFetch(() => [200, {}]);
    otherTab({ accessToken: null, refreshToken: null, user: null });
    await expect(refreshSession()).resolves.toBe(false);
    expect(spy).not.toHaveBeenCalled();
  });

  it('stays logged in when the server is busy and logs out only after a clear no', async () => {
    let status = 429;
    mockFetch(() => [status, { code: 'X', message: 'x', status }]);
    await expect(refreshSession()).rejects.toThrow();
    expect(useAuthStore.getState().refreshToken).toBe('r1');
    status = 401;
    await expect(refreshSession()).resolves.toBe(false);
    expect(useAuthStore.getState().refreshToken).toBeNull();
  });

  it('follows a logout in another tab and forgets the loaded data', async () => {
    const stop = followSession();
    queryClient.setQueryData(['transactions'], ['private']);
    otherTab({ accessToken: null, refreshToken: null, user: null });
    window.dispatchEvent(new StorageEvent('storage', { key: KEY }));
    await vi.waitFor(() => expect(useAuthStore.getState().accessToken).toBeNull());
    expect(queryClient.getQueryData(['transactions'])).toBeUndefined();
    stop();
  });

  it('keeps loaded data when the same person only gets new tokens', () => {
    const stop = followSession();
    queryClient.setQueryData(['transactions'], ['mine']);
    useAuthStore.getState().setSession({ accessToken: 'a2', refreshToken: 'r2', expiresIn: 900 });
    expect(queryClient.getQueryData(['transactions'])).toEqual(['mine']);
    stop();
  });

  it('logs out on this device even when the server can not be reached', async () => {
    vi.spyOn(globalThis, 'fetch').mockRejectedValue(new TypeError('Failed to fetch'));
    await expect(logout()).resolves.toBeUndefined();
    expect(useAuthStore.getState().accessToken).toBeNull();
  });
});
