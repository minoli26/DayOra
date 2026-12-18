import { create } from 'zustand';
import { persist } from 'zustand/middleware';

export type Theme = 'light' | 'dark' | 'system';

interface ThemeState {
  theme: Theme;
  setTheme: (theme: Theme) => void;
}

export const useThemeStore = create<ThemeState>()(
  persist(
    (set) => ({
      theme: 'light',
      setTheme: (theme) => set({ theme }),
    }),
    {
      name: 'dayora-theme',
      // v1: the app starts in light mode. Anyone who only had the old "follow my device" default is moved to light;
      // dark (or "system" picked on purpose later) is still available from the toggle and Settings.
      version: 1,
      migrate: (stored) => {
        const s = stored as { theme?: Theme };
        return { theme: !s?.theme || s.theme === 'system' ? 'light' : s.theme } as ThemeState;
      },
    },
  ),
);

export function resolveDark(theme: Theme): boolean {
  if (theme === 'dark') return true;
  if (theme === 'light') return false;
  return typeof window !== 'undefined' && window.matchMedia?.('(prefers-color-scheme: dark)').matches;
}

/** Applies the theme class on <html>. */
export function applyTheme(theme: Theme) {
  document.documentElement.classList.toggle('dark', resolveDark(theme));
}
