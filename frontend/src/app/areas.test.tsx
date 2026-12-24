import { fireEvent, screen, waitFor, within } from '@testing-library/react';
import { Route, Routes } from 'react-router-dom';
import { mockFetch, renderWithProviders } from '@/test/utils';
import { useAuthStore } from '@/stores/authStore';
import { AppLayout } from './AppLayout';
import { AreaPage } from '@/pages/AreaPage';
import { defaultAreasFor, enabledAreas } from './areas';

function login(areas?: ('STUDY' | 'WORK' | 'PERSONAL' | 'MONEY')[]) {
  useAuthStore.getState().setSession({
    accessToken: 't', refreshToken: 'r', expiresIn: 900,
    user: { id: 'u', name: 'Nimal', email: 'n@x.lk', role: 'USER', profile: { onboardingCompleted: true, areas } },
  });
}

function renderShell(route: string) {
  renderWithProviders(
    <Routes>
      <Route path="/" element={<AppLayout />}>
        <Route index element={<p>Home</p>} />
        <Route path="area/:slug" element={<AreaPage />} />
        <Route path="*" element={<p>Some page</p>} />
      </Route>
    </Routes>,
    { route },
  );
}

const sidebar = () => screen.getAllByRole('navigation', { name: 'Main' })[0];

describe('areas', () => {
  beforeEach(() => useAuthStore.getState().clear());

  it('suggests areas from the user type and treats an empty choice as everything', () => {
    expect(defaultAreasFor('WORKER')).not.toContain('STUDY');
    expect(defaultAreasFor('STUDENT')).not.toContain('WORK');
    expect(defaultAreasFor('BOTH')).toHaveLength(4);
    expect(enabledAreas(undefined)).toHaveLength(4);
    expect(enabledAreas(['WORK']).map((a) => a.label)).toEqual(['Work']);
  });

  it('sidebar shows only the switched-on areas, collapsed on the Today page', () => {
    login(['MONEY', 'WORK']);
    renderShell('/');
    const nav = within(sidebar());
    expect(nav.getByRole('link', { name: 'Money' })).toBeInTheDocument();
    expect(nav.getByRole('link', { name: 'Work' })).toBeInTheDocument();
    expect(nav.queryByRole('link', { name: 'Study' })).not.toBeInTheDocument();
    // pages stay hidden until you open an area
    expect(nav.queryByRole('link', { name: 'Tasks' })).not.toBeInTheDocument();
    // Workload covers every area, so it sits under Today
    expect(nav.getByRole('link', { name: 'Workload' })).toBeInTheDocument();
  });

  it('the light/dark button also saves the choice in the profile, so it is still there after a refresh', async () => {
    login();
    const calls = mockFetch((url, init) => (url.includes('/api/me/profile')
      ? [200, { ...useAuthStore.getState().user, profile: { onboardingCompleted: true, ...JSON.parse(String(init?.body)) } }] : [200, []]));
    renderShell('/');
    fireEvent.click(screen.getByRole('button', { name: 'Switch to dark mode' }));
    expect(screen.getByRole('button', { name: 'Switch to light mode' })).toBeInTheDocument();
    await waitFor(() => expect(useAuthStore.getState().user?.profile?.theme).toBe('DARK'));
    expect(calls).toHaveBeenCalledWith(expect.stringContaining('/api/me/profile'), expect.objectContaining({ method: 'PUT' }));
    fireEvent.click(screen.getByRole('button', { name: 'Switch to light mode' }));
    await waitFor(() => expect(useAuthStore.getState().user?.profile?.theme).toBe('LIGHT'));
  });

  it('expands the area you are in', () => {
    login(['MONEY', 'WORK']);
    renderShell('/tasks');
    const nav = within(sidebar());
    expect(nav.getByRole('link', { name: 'Tasks' })).toBeInTheDocument();
    expect(nav.getByRole('link', { name: 'Projects' })).toBeInTheDocument();
    expect(nav.queryByRole('link', { name: 'Budgets' })).not.toBeInTheDocument();
  });

  it('the arrow closes the area you are in, opens it again, and opens other areas too', () => {
    login(['MONEY', 'WORK']);
    renderShell('/tasks');
    const nav = within(sidebar());
    fireEvent.click(nav.getByRole('button', { name: 'Close Work' }));
    expect(nav.queryByRole('link', { name: 'Tasks' })).not.toBeInTheDocument();
    fireEvent.click(nav.getByRole('button', { name: 'Open Work' }));
    expect(nav.getByRole('link', { name: 'Tasks' })).toBeInTheDocument();
    fireEvent.click(nav.getByRole('button', { name: 'Open Money' }));
    expect(nav.getByRole('link', { name: 'Budgets' })).toBeInTheDocument();
    expect(nav.getByRole('button', { name: 'Close Money' })).toHaveAttribute('aria-expanded', 'true');
  });

  it('area page lists the pages of that area', () => {
    login(['MONEY', 'STUDY']);
    renderShell('/area/study');
    expect(screen.getByRole('heading', { level: 1, name: 'Study' })).toBeInTheDocument();
    const main = within(screen.getByRole('main'));
    expect(main.getByRole('link', { name: /Timetable.*Weekly classes/ })).toBeInTheDocument();
    expect(main.getByRole('link', { name: /Flashcards.*spaced-repetition/ })).toBeInTheDocument();
    expect(main.queryByText(/is switched off/)).not.toBeInTheDocument();
  });

  it('offers to switch on an area that is off', () => {
    login(['MONEY', 'WORK']);
    renderShell('/area/study');
    expect(screen.getByText(/Study is switched off/)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Add Study to my menu' })).toBeInTheDocument();
  });
});
