import { useEffect, type ReactNode } from 'react';
import { setRefreshHandler } from '@/lib/api';
import { useAuthStore } from '@/stores/authStore';
import { useThemeStore } from '@/stores/themeStore';
import { msUntilRefresh, refreshSession } from './session';

/**
 * Keeps the user logged in (E01-05): registers the 401 refresh handler and refreshes the access token
 * proactively one minute before it expires. Also applies the theme saved in the profile.
 */
export function AuthSessionProvider({ children }: { children: ReactNode }) {
  const expiresAt = useAuthStore((s) => s.expiresAt);
  const profileTheme = useAuthStore((s) => s.user?.profile?.theme);
  const setTheme = useThemeStore((s) => s.setTheme);

  useEffect(() => {
    setRefreshHandler(refreshSession);
    return () => setRefreshHandler(null);
  }, []);

  useEffect(() => {
    const wait = msUntilRefresh(expiresAt);
    if (wait === null) return;
    const timer = window.setTimeout(() => void refreshSession(), wait);
    return () => window.clearTimeout(timer);
  }, [expiresAt]);

  useEffect(() => {
    if (profileTheme) setTheme(profileTheme.toLowerCase() as 'light' | 'dark' | 'system');
  }, [profileTheme, setTheme]);

  return <>{children}</>;
}
