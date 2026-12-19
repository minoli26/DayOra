import { authApi } from './api';
import { useAuthStore } from '@/stores/authStore';
import { ApiError } from '@/lib/api';
import { queryClient } from '@/lib/queryClient';

/**
 * Refresh the access token with the stored refresh token (rotation). Returns false when the session is over. Without
 * an answer from the server the session may still be valid: the user stays logged in and the error is passed on.
 */
export async function refreshSession(): Promise<boolean> {
  const refreshToken = useAuthStore.getState().refreshToken;
  if (!refreshToken) return false;
  try {
    const res = await authApi.refresh(refreshToken);
    useAuthStore.getState().setSession(res);
    return true;
  } catch (err) {
    if (!(err instanceof ApiError && err.status >= 400 && err.status < 500)) throw err;
    useAuthStore.getState().clear();
    return false;
  }
}

/** Revokes the refresh token on the server, then clears everything stored in the browser (E01-03). */
export async function logout(): Promise<void> {
  const refreshToken = useAuthStore.getState().refreshToken;
  try {
    if (refreshToken) await authApi.logout(refreshToken);
  } finally {
    useAuthStore.getState().clear();
    queryClient.clear();
  }
}

/** Milliseconds until we should refresh: one minute before expiry, never negative. */
export function msUntilRefresh(expiresAt: number | null, now: number = Date.now()): number | null {
  if (!expiresAt) return null;
  return Math.max(0, expiresAt - now - 60_000);
}
