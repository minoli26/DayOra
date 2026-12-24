import { useEffect } from 'react';
import { QueryClientProvider } from '@tanstack/react-query';
import { RouterProvider } from 'react-router-dom';
import { queryClient } from '@/lib/queryClient';
import { router } from '@/app/router';
import { Compose } from '@/app/ProtectedRoute';
import { collect } from '@/app/registry';
import { Crash, ErrorBoundary } from '@/components/ui';
import { applyTheme, useThemeStore } from '@/stores/themeStore';

function ThemeSync() {
  const theme = useThemeStore((s) => s.theme);
  useEffect(() => {
    applyTheme(theme);
    if (theme !== 'system') return;
    const mq = window.matchMedia('(prefers-color-scheme: dark)');
    const onChange = () => applyTheme('system');
    mq.addEventListener('change', onChange);
    return () => mq.removeEventListener('change', onChange);
  }, [theme]);
  return null;
}

export default function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <ThemeSync />
      <ErrorBoundary fallback={() => <Crash title="DayOra could not start" onRetry={() => window.location.reload()} />}>
        <Compose wrappers={collect((m) => m.providers)}>
          <RouterProvider router={router} />
        </Compose>
      </ErrorBoundary>
    </QueryClientProvider>
  );
}
