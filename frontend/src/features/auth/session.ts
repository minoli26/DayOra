import { authApi } from './api';
import { useAuthStore } from '@/stores/authStore';
import { ApiError } from '@/lib/api';
import { queryClient } from '@/lib/queryClient';

/**
 * Refresh the access token with the stored refresh token (rotation). Returns false when the session is over. Without
 * an answer from the server the session may still be valid: the user stays logged in and the error is passed on.
 *
 * All tabs share one session and a refresh token works once, so only one tab at a time may use it. The others wait and
 * then find the new tokens in the shared storage.
 */
export async function refreshSession(): Promise<boolean> {
  const used = useAuthStore.getState().refreshToken;
  if (!used) return false;
  const run = () => exchange(used);
  return navigator.locks ? navigator.locks.request('dayora-refresh', run) : run();
}

async function exchange(used: string): Promise<boolean> {
  await useAuthStore.persist.rehydrate();
  const refreshToken = useAuthStore.getState().refreshToken;
  if (!refreshToken) return false; // another tab logged out
  if (refreshToken !== used) return true; // another tab refreshed
  try {
    const res = await authApi.refresh(refreshToken);
    useAuthStore.getState().setSession(res);
    return true;
  } catch (err) {
    // only a clear "no" ends the session; "too many requests" or a server problem does not
    if (!(err instanceof ApiError && (err.status === 400 || err.status === 401))) throw err;
    useAuthStore.getState().clear();
    return false;
  }
}

/** Revokes the refresh token on the server, then clears everything stored in the browser (E01-03). */
export async function logout(): Promise<void> {
  const refreshToken = useAuthStore.getState().refreshToken;
  try {
    if (refreshToken) await authApi.logout(refreshToken);
  } catch {
    // the user wants to leave this device, also when the server can't be reached
  } finally {
    useAuthStore.getState().clear();
    queryClient.clear();
  }
}

/**
 * Follows logins, logouts and refreshes of other tabs, and forgets loaded data as soon as another person (or nobody) is
 * logged in. Returns a function that stops it.
 */
export function followSession(): () => void {
  const onStorage = (e: StorageEvent) => {
    if (e.key === useAuthStore.persist.getOptions().name) void useAuthStore.persist.rehydrate();
  };
  window.addEventListener('storage', onStorage);
  const stop = useAuthStore.subscribe((now, before) => {
    if (before.user && before.user.id !== now.user?.id) queryClient.clear();
  });
  return () => {
    window.removeEventListener('storage', onStorage);
    stop();
  };
}

/** Milliseconds until we should refresh: one minute before expiry, never negative. */
export function msUntilRefresh(expiresAt: number | null, now: number = Date.now()): number | null {
  if (!expiresAt) return null;
  return Math.max(0, expiresAt - now - 60_000);
}
