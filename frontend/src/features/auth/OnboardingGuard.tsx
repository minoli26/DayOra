import { useEffect, type ReactNode } from 'react';
import { Navigate } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { useAuthStore } from '@/stores/authStore';
import { Spinner } from '@/components/ui';
import { authApi } from './api';

/** Loads the current user and sends people who have not finished onboarding to the wizard (E01-06). */
export function OnboardingGuard({ children }: { children: ReactNode }) {
  const setUser = useAuthStore((s) => s.setUser);
  const { data: user, isLoading } = useQuery({ queryKey: ['me'], queryFn: authApi.me, staleTime: 60_000 });

  useEffect(() => {
    if (user) setUser(user);
  }, [user, setUser]);

  if (isLoading) return <Spinner />;
  if (user && !user.profile.onboardingCompleted) return <Navigate to="/onboarding" replace />;
  return <>{children}</>;
}
