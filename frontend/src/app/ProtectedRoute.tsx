import type { ReactNode } from 'react';
import { Navigate, useLocation } from 'react-router-dom';
import { useAuthStore } from '@/stores/authStore';

/** Sends unauthenticated users to /login and remembers where they wanted to go (E00-03, E01-05). */
export function ProtectedRoute({ children }: { children: ReactNode }) {
  const token = useAuthStore((s) => s.accessToken);
  const location = useLocation();
  if (!token) {
    return <Navigate to="/login" replace state={{ from: location.pathname + location.search }} />;
  }
  return <>{children}</>;
}

/** Public-only pages (login/register) bounce logged-in users to the dashboard. */
export function PublicOnlyRoute({ children }: { children: ReactNode }) {
  const token = useAuthStore((s) => s.accessToken);
  if (token) return <Navigate to="/" replace />;
  return <>{children}</>;
}

/** Applies a list of wrapper components around children. */
export function Compose({ wrappers, children }: { wrappers: React.ComponentType<{ children: ReactNode }>[]; children: ReactNode }) {
  return wrappers.reduceRight<ReactNode>((acc, Wrapper) => <Wrapper>{acc}</Wrapper>, children);
}
