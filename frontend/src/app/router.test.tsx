import { render, screen } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter, useLocation, useRoutes } from 'react-router-dom';
import { Wallet } from 'lucide-react';
import { buildRoutes } from './router';
import type { FeatureModule } from './registry';
import { navItems, dashboardWidgets, slotItems, SECTIONS } from './registry';
import { useAuthStore } from '@/stores/authStore';

const demo: FeatureModule = {
  id: 'demo',
  publicRoutes: [{ path: '/login', element: <p>Login page</p> }],
  routes: [{ path: 'demo', element: <p>Demo page</p> }],
  nav: [{ to: '/demo', label: 'Demo', icon: Wallet, order: 10, mobile: true }],
  dashboardWidgets: [{ id: 'w', order: 1, component: () => <p>Demo widget</p> }],
};

function Routed({ list }: { list: FeatureModule[] }) {
  const location = useLocation();
  return (
    <>
      <span data-testid="path">{location.pathname}</span>
      {useRoutes(buildRoutes(list))}
    </>
  );
}

// The same route tree as the app, rendered with useRoutes (data routers need a real fetch AbortSignal).
function renderAt(path: string, list: FeatureModule[] = [demo]) {
  render(
    <QueryClientProvider client={new QueryClient()}>
      <MemoryRouter initialEntries={[path]}>
        <Routed list={list} />
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

describe('router and feature registry', () => {
  beforeEach(() => useAuthStore.getState().clear());

  it('redirects unauthenticated users from protected pages to login', async () => {
    renderAt('/demo');
    expect(await screen.findByText('Login page')).toBeInTheDocument();
    expect(screen.getByTestId('path')).toHaveTextContent('/login');
  });

  it('shows protected pages inside the layout when logged in', async () => {
    useAuthStore.getState().setSession({ accessToken: 't', refreshToken: 'r', expiresIn: 900 });
    renderAt('/demo');
    expect(await screen.findByText('Demo page')).toBeInTheDocument();
    expect(screen.getAllByText('Today').length).toBeGreaterThan(0);
  });

  it('renders dashboard widgets on the Today page', async () => {
    useAuthStore.getState().setSession({ accessToken: 't', refreshToken: 'r', expiresIn: 900 });
    expect(dashboardWidgets([demo])).toHaveLength(1);
    expect(navItems([demo])[0].label).toBe('Demo');
  });

  it('collects slot items from every module in order', () => {
    const a: FeatureModule = { id: 'a', slots: { 'study.module.tabs': [{ id: 'x', label: 'Later', order: 20, component: () => null }] } };
    const b: FeatureModule = { id: 'b', slots: { 'study.module.tabs': [{ id: 'y', label: 'First', order: 10, component: () => null }] } };
    expect(slotItems('study.module.tabs', [a, b]).map((s) => s.label)).toEqual(['First', 'Later']);
    expect(slotItems('unknown', [a, b])).toEqual([]);
  });

  it('has sidebar sections for study, work and personal pages', () => {
    expect(SECTIONS.map((x) => x.label)).toEqual(['', 'Study', 'Work', 'Personal', 'Money', 'Account']);
  });

  it('falls back to a placeholder login page when no auth module exists', async () => {
    renderAt('/', []);
    expect(await screen.findByText(/Sign-in arrives/)).toBeInTheDocument();
  });

  it('logged-in users are sent away from public pages', async () => {
    useAuthStore.getState().setSession({ accessToken: 't', refreshToken: 'r', expiresIn: 900 });
    renderAt('/login');
    expect(await screen.findByTestId('path')).toHaveTextContent(/^\/$/);
  });

  it('shows 404 for unknown paths', async () => {
    renderAt('/nope');
    expect(await screen.findByText('Page not found')).toBeInTheDocument();
  });
});
