import { api, ApiError, buildUrl, setRefreshHandler } from './api';
import { useAuthStore } from '@/stores/authStore';
import { mockFetch } from '@/test/utils';

describe('api client', () => {
  beforeEach(() => {
    useAuthStore.getState().clear();
    setRefreshHandler(null);
  });

  it('builds urls and skips empty query values', () => {
    expect(buildUrl('/api/x', { a: 1, b: '', c: undefined, d: 'x y' })).toBe('/api/x?a=1&d=x+y');
  });

  it('sends the bearer token and parses json', async () => {
    useAuthStore.getState().setSession({ accessToken: 'abc', refreshToken: 'r', expiresIn: 900 });
    const spy = mockFetch(() => [200, { ok: true }]);
    await expect(api('/api/me')).resolves.toEqual({ ok: true });
    const init = spy.mock.calls[0][1] as RequestInit;
    expect((init.headers as Record<string, string>).Authorization).toBe('Bearer abc');
  });

  it('turns the standard error body into ApiError with field errors', async () => {
    mockFetch(() => [400, { code: 'VALIDATION_FAILED', message: 'Some fields are invalid', status: 400,
      fieldErrors: [{ field: 'amount', message: 'must be greater than 0' }] }]);
    const err = (await api('/api/transactions', { method: 'POST', body: {} }).catch((e) => e)) as ApiError;
    expect(err).toBeInstanceOf(ApiError);
    expect(err.code).toBe('VALIDATION_FAILED');
    expect(err.fieldMap()).toEqual({ amount: 'must be greater than 0' });
  });

  it('refreshes once on 401 and retries the request', async () => {
    useAuthStore.getState().setSession({ accessToken: 'old', refreshToken: 'r', expiresIn: 900 });
    setRefreshHandler(async () => {
      useAuthStore.getState().setSession({ accessToken: 'new', refreshToken: 'r2', expiresIn: 900 });
      return true;
    });
    let calls = 0;
    mockFetch((_url, init) => {
      calls++;
      const auth = (init?.headers as Record<string, string>).Authorization;
      return auth === 'Bearer new' ? [200, { id: 1 }] : [401, { code: 'UNAUTHENTICATED', message: 'Please log in', status: 401 }];
    });
    await expect(api('/api/me')).resolves.toEqual({ id: 1 });
    expect(calls).toBe(2);
  });

  it('clears the session when refresh fails', async () => {
    useAuthStore.getState().setSession({ accessToken: 'old', refreshToken: 'r', expiresIn: 900 });
    setRefreshHandler(async () => false);
    mockFetch(() => [401, { code: 'UNAUTHENTICATED', message: 'Please log in', status: 401 }]);
    await expect(api('/api/me')).rejects.toBeInstanceOf(ApiError);
    expect(useAuthStore.getState().accessToken).toBeNull();
  });
});
