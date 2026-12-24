import { useEffect, type ReactNode } from 'react';
import { setRefreshHandler } from '@/lib/api';
import { useAuthStore } from '@/stores/authStore';
import { useThemeStore } from '@/stores/themeStore';
import { followSession, msUntilRefresh, refreshSession } from './session';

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

  useEffect(() => followSession(), []);

  useEffect(() => {
    const wait = msUntilRefresh(expiresAt);
    if (wait === null) return;
    const timer = window.setTimeout(() => void refreshSession().catch(() => undefined), wait);
    return () => window.clearTimeout(timer);
  }, [expiresAt]);

  useEffect(() => {
    // A saved LIGHT or DARK choice wins. SYSTEM is the account default, so it leaves the device's own choice
    // (light unless the user switched) instead of following the operating system into dark mode.
    if (profileTheme === 'LIGHT' || profileTheme === 'DARK') setTheme(profileTheme.toLowerCase() as 'light' | 'dark');
  }, [profileTheme, setTheme]);

  return <>{children}</>;
}
