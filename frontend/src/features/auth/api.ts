import { api } from '@/lib/api';
import { useAuthStore, type SessionUser } from '@/stores/authStore';
import type { AreaCode } from '@/app/areas';

export type UserType = 'STUDENT' | 'WORKER' | 'BOTH';
export type IncomeType = 'ALLOWANCE' | 'SALARY' | 'PART_TIME' | 'SCHOLARSHIP' | 'OTHER';
export type StudyTime = 'MORNING' | 'AFTERNOON' | 'EVENING' | 'NIGHT';
export type ThemePref = 'LIGHT' | 'DARK' | 'SYSTEM';

export interface Profile {
  userType: UserType | null;
  incomeType: IncomeType | null;
  paydayDay: number | null;
  currency: string;
  sleepStart: string | null;
  sleepEnd: string | null;
  preferredStudyTime: StudyTime | null;
  theme: ThemePref;
  notifyBudgetAlerts: boolean;
  notifyBillReminders: boolean;
  notifyEmail: boolean;
  /** Areas of the app switched on. */
  areas: AreaCode[];
  onboardingCompleted: boolean;
}

export interface User extends SessionUser {
  profile: Profile;
}

export interface TokenResponse {
  accessToken: string;
  refreshToken: string;
  expiresIn: number;
  user: User;
}

export interface OnboardingRequest {
  userType: UserType;
  incomeType: IncomeType;
  paydayDay: number | null;
  currency?: string;
  sleepStart: string | null;
  sleepEnd: string | null;
  preferredStudyTime: StudyTime | null;
  areas?: AreaCode[];
}

export type ProfileUpdate = Partial<Omit<Profile, 'onboardingCompleted'>> & { name?: string };

function storeSession(res: TokenResponse) {
  useAuthStore.getState().setSession(res);
  return res;
}

export const authApi = {
  login: (email: string, password: string) =>
    api<TokenResponse>('/api/auth/login', { method: 'POST', body: { email, password }, anonymous: true }).then(storeSession),
  register: (name: string, email: string, password: string) =>
    api<TokenResponse>('/api/auth/register', { method: 'POST', body: { name, email, password }, anonymous: true }).then(storeSession),
  refresh: (refreshToken: string) =>
    api<TokenResponse>('/api/auth/refresh', { method: 'POST', body: { refreshToken }, anonymous: true }),
  logout: (refreshToken: string) =>
    api<void>('/api/auth/logout', { method: 'POST', body: { refreshToken }, anonymous: true }),
  forgotPassword: (email: string) =>
    api<void>('/api/auth/forgot-password', { method: 'POST', body: { email }, anonymous: true }),
  resetPassword: (token: string, newPassword: string) =>
    api<void>('/api/auth/reset-password', { method: 'POST', body: { token, newPassword }, anonymous: true }),
  me: () => api<User>('/api/me'),
  completeOnboarding: (req: OnboardingRequest) => api<User>('/api/me/onboarding', { method: 'PUT', body: req }),
  updateProfile: (req: ProfileUpdate) => api<User>('/api/me/profile', { method: 'PUT', body: req }),
  changePassword: (currentPassword: string, newPassword: string) =>
    api<void>('/api/me/password', { method: 'PUT', body: { currentPassword, newPassword } }),
};
