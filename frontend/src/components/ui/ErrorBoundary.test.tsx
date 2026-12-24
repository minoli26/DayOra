import { cleanup, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { createMemoryRouter, RouterProvider } from 'react-router-dom';
import { QueryClientProvider } from '@tanstack/react-query';
import { buildRoutes } from '@/app/router';
import { lazyPage } from '@/app/lazyPage';
import { queryClient } from '@/lib/queryClient';
import { useAuthStore } from '@/stores/authStore';
import { CardBoundary } from './ErrorBoundary';

const Broken = (): never => { throw new Error('broken page'); };

describe('errors stay where they happen', () => {
  beforeEach(() => { vi.spyOn(console, 'error').mockImplementation(() => undefined); });
  // the page goes first: signing out while it is open would start a redirect
  afterEach(() => { cleanup(); vi.restoreAllMocks(); useAuthStore.getState().clear(); });

  it('shows a message for a broken page and keeps the menu', async () => {
    useAuthStore.getState().setSession({ accessToken: 't', refreshToken: 'r', expiresIn: 900 });
    const router = createMemoryRouter(buildRoutes([{ id: 'x', routes: [{ path: 'broken', element: <Broken /> }] }]), { initialEntries: ['/broken'] });
    render(<QueryClientProvider client={queryClient}><RouterProvider router={router} /></QueryClientProvider>);
    expect(await screen.findByText('This page could not be shown')).toBeInTheDocument();
    expect(screen.getByRole('navigation', { name: 'Main' })).toBeInTheDocument();
  });

  it('shows the same message when the code of a page can not be downloaded', async () => {
    useAuthStore.getState().setSession({ accessToken: 't', refreshToken: 'r', expiresIn: 900 });
    const missing = lazyPage<'Page'>(() => Promise.reject(new TypeError('Failed to fetch dynamically imported module')), 'Page');
    const router = createMemoryRouter(buildRoutes([{ id: 'x', routes: [{ path: 'missing', element: missing }] }]), { initialEntries: ['/missing'] });
    render(<QueryClientProvider client={queryClient}><RouterProvider router={router} /></QueryClientProvider>);
    expect(await screen.findByText('This page could not be shown')).toBeInTheDocument();
  });

  it('replaces only the broken card and can try again', async () => {
    let broken = true;
    const Card = () => { if (broken) throw new Error('x'); return <p>Balance</p>; };
    render(<><CardBoundary><Card /></CardBoundary><p>Other card</p></>);
    expect(screen.getByText('Other card')).toBeInTheDocument();
    broken = false;
    await userEvent.click(screen.getByRole('button', { name: 'Try again' }));
    expect(screen.getByText('Balance')).toBeInTheDocument();
  });
});
