import { createBrowserRouter, type RouteObject } from 'react-router-dom';
import { AppLayout } from './AppLayout';
import { Compose, ProtectedRoute, PublicOnlyRoute } from './ProtectedRoute';
import { collect, modules, type FeatureModule } from './registry';
import { DashboardPage } from '@/pages/DashboardPage';
import { AreaPage } from '@/pages/AreaPage';
import { NotFoundPage } from '@/pages/NotFoundPage';
import { AuthMissingPage } from '@/pages/AuthMissingPage';
import { Crash } from '@/components/ui';

/** A failed page is loaded again from the start: its code may be what is missing, e.g. after an update. */
const crash = <Crash onRetry={() => window.location.reload()} />;
const guarded = (routes: RouteObject[]) => routes.map((r) => ({ errorElement: crash, ...r }) as RouteObject);

/** Builds the route tree from every feature module (E00-03). */
export function buildRoutes(list: FeatureModule[] = modules): RouteObject[] {
  const guards = collect((m) => m.guards, list);
  const publicRoutes = collect((m) => m.publicRoutes, list);
  const hasLogin = publicRoutes.some((r) => r.path === '/login');
  const protect = (element: React.ReactNode) => (
    <ProtectedRoute>
      <Compose wrappers={guards}>{element}</Compose>
    </ProtectedRoute>
  );

  return [
    ...guarded(publicRoutes).map((r) => ({ ...r, element: <PublicOnlyRoute>{r.element}</PublicOnlyRoute> })),
    ...(hasLogin ? [] : [{ path: '/login', element: <AuthMissingPage /> }]),
    ...guarded(collect((m) => m.standaloneRoutes, list)).map((r) => ({ ...r, element: <ProtectedRoute>{r.element}</ProtectedRoute> })),
    {
      path: '/',
      element: protect(<AppLayout />),
      errorElement: crash,
      // errors stay inside the layout, so the menu keeps working
      children: guarded([
        { index: true, element: <DashboardPage /> },
        { path: 'area/:slug', element: <AreaPage /> },
        ...collect((m) => m.routes, list),
      ]),
    },
    { path: '*', element: <NotFoundPage /> },
  ];
}

export const router = createBrowserRouter(buildRoutes());
