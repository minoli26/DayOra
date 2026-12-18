import { create } from 'zustand';
import { persist } from 'zustand/middleware';

/** Minimal user shape the shell needs; the auth feature (E01) stores the full profile here. */
export interface SessionUser {
  id: string;
  name: string;
  email: string;
  role: 'USER' | 'ADMIN';
  profile?: {
    onboardingCompleted?: boolean;
    theme?: 'LIGHT' | 'DARK' | 'SYSTEM';
    /** Areas of the app the user has switched on (see app/areas.ts). */
    areas?: ('STUDY' | 'WORK' | 'PERSONAL' | 'MONEY')[];
  };
}

interface AuthState {
  accessToken: string | null;
  refreshToken: string | null;
  /** epoch ms when the access token expires */
  expiresAt: number | null;
  user: SessionUser | null;
  setSession: (s: { accessToken: string; refreshToken: string; expiresIn: number; user?: SessionUser }) => void;
  setUser: (user: SessionUser) => void;
  clear: () => void;
}

/** Session state (Zustand, persisted to localStorage so the user stays logged in). */
export const useAuthStore = create<AuthState>()(
  persist(
    (set) => ({
      accessToken: null,
      refreshToken: null,
      expiresAt: null,
      user: null,
      setSession: ({ accessToken, refreshToken, expiresIn, user }) =>
        set((state) => ({
          accessToken,
          refreshToken,
          expiresAt: Date.now() + expiresIn * 1000,
          user: user ?? state.user,
        })),
      setUser: (user) => set({ user }),
      clear: () => set({ accessToken: null, refreshToken: null, expiresAt: null, user: null }),
    }),
    { name: 'dayora-auth' },
  ),
);

export const isAuthenticated = () => Boolean(useAuthStore.getState().accessToken);
