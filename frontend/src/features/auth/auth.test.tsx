import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { Route, Routes } from 'react-router-dom';
import { renderWithProviders, mockFetch } from '@/test/utils';
import { useAuthStore } from '@/stores/authStore';
import { LoginPage } from './pages/LoginPage';
import { RegisterPage } from './pages/RegisterPage';
import { OnboardingPage } from './pages/OnboardingPage';
import { msUntilRefresh } from './session';
import { validateEmail, validatePassword } from './validation';

const user = (onboarded: boolean) => ({
  id: 'u1', name: 'Nimal Perera', email: 'nimal@test.lk', role: 'USER',
  profile: { onboardingCompleted: onboarded, currency: 'LKR', theme: 'SYSTEM' },
});

function withRoutes(page: React.ReactElement, path: string) {
  return (
    <Routes>
      <Route path={path} element={page} />
      <Route path="/" element={<p>Dashboard</p>} />
      <Route path="/onboarding" element={<p>Onboarding wizard</p>} />
    </Routes>
  );
}

describe('auth feature', () => {
  beforeEach(() => useAuthStore.getState().clear());

  it('validates email and password rules', () => {
    expect(validateEmail('bad')).toBe('Enter a valid email address');
    expect(validateEmail('a@b.lk')).toBeUndefined();
    expect(validatePassword('short')).toMatch(/at least 8/);
  });

  it('schedules token refresh one minute before expiry', () => {
    expect(msUntilRefresh(null)).toBeNull();
    expect(msUntilRefresh(1_000_000, 0)).toBe(940_000);
    expect(msUntilRefresh(10_000, 0)).toBe(0);
  });

  it('shows validation errors before calling the API', async () => {
    const spy = mockFetch(() => [200, {}]);
    renderWithProviders(withRoutes(<LoginPage />, '/login'), { route: '/login' });
    await userEvent.click(screen.getByRole('button', { name: 'Log in' }));
    expect(screen.getByText('Email is required')).toBeInTheDocument();
    expect(spy).not.toHaveBeenCalled();
  });

  it('logs in, stores the session and goes to the dashboard', async () => {
    mockFetch(() => [200, { accessToken: 'a', refreshToken: 'r', expiresIn: 900, user: user(true) }]);
    renderWithProviders(withRoutes(<LoginPage />, '/login'), { route: '/login' });
    await userEvent.type(screen.getByLabelText('Email'), 'nimal@test.lk');
    await userEvent.type(screen.getByLabelText('Password'), 'Passw0rd!');
    await userEvent.click(screen.getByRole('button', { name: 'Log in' }));
    expect(await screen.findByText('Dashboard')).toBeInTheDocument();
    expect(useAuthStore.getState().accessToken).toBe('a');
  });

  it('shows the generic error for wrong credentials', async () => {
    mockFetch(() => [401, { code: 'INVALID_CREDENTIALS', message: 'Invalid email or password', status: 401 }]);
    renderWithProviders(withRoutes(<LoginPage />, '/login'), { route: '/login' });
    await userEvent.type(screen.getByLabelText('Email'), 'nimal@test.lk');
    await userEvent.type(screen.getByLabelText('Password'), 'wrong-pass');
    await userEvent.click(screen.getByRole('button', { name: 'Log in' }));
    expect(await screen.findByRole('alert')).toHaveTextContent('Invalid email or password');
  });

  it('registers and redirects to onboarding', async () => {
    mockFetch(() => [201, { accessToken: 'a', refreshToken: 'r', expiresIn: 900, user: user(false) }]);
    renderWithProviders(withRoutes(<RegisterPage />, '/register'), { route: '/register' });
    await userEvent.type(screen.getByLabelText('Name'), 'Nimal');
    await userEvent.type(screen.getByLabelText('Email'), 'nimal@test.lk');
    await userEvent.type(screen.getByLabelText('Password'), 'Passw0rd!');
    await userEvent.type(screen.getByLabelText('Confirm password'), 'Passw0rd!');
    await userEvent.click(screen.getByRole('button', { name: 'Create account' }));
    expect(await screen.findByText('Onboarding wizard')).toBeInTheDocument();
  });

  it('onboarding needs at least one area', async () => {
    mockFetch(() => [200, user(true)]);
    renderWithProviders(withRoutes(<OnboardingPage />, '/onboarding-test'), { route: '/onboarding-test' });
    await userEvent.click(screen.getByRole('button', { name: 'Continue' }));
    for (const name of [/^Money/, /^Study/, /^Personal/]) await userEvent.click(screen.getByRole('button', { name }));
    expect(screen.getByText('Pick at least one.')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Continue' })).toBeDisabled();
  });

  it('onboarding wizard walks through 4 steps and saves the profile', async () => {
    const spy = mockFetch(() => [200, user(true)]);
    renderWithProviders(withRoutes(<OnboardingPage />, '/onboarding-test'), { route: '/onboarding-test' });
    await userEvent.click(screen.getByRole('button', { name: /Working/ }));
    await userEvent.click(screen.getByRole('button', { name: 'Continue' }));
    // areas step: a working person starts with Money, Work and Personal; they add Study (external degree)
    expect(screen.getByRole('button', { name: /^Study/ })).toHaveAttribute('aria-pressed', 'false');
    expect(screen.getByRole('button', { name: /^Work/ })).toHaveAttribute('aria-pressed', 'true');
    await userEvent.click(screen.getByRole('button', { name: /^Study/ }));
    await userEvent.click(screen.getByRole('button', { name: 'Continue' }));
    expect(screen.getByLabelText(/Payday/)).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Continue' }));
    await userEvent.click(screen.getByRole('button', { name: 'Finish' }));
    await waitFor(() => expect(spy).toHaveBeenCalled());
    const body = JSON.parse(String((spy.mock.calls[0][1] as RequestInit).body));
    expect(body).toMatchObject({ userType: 'WORKER', incomeType: 'ALLOWANCE', currency: 'LKR', paydayDay: 1 });
    expect([...body.areas].sort()).toEqual(['MONEY', 'PERSONAL', 'STUDY', 'WORK']);
    expect(await screen.findByText('Dashboard')).toBeInTheDocument();
  });
});

describe('password eye button', () => {
  it('shows and hides what was typed', async () => {
    renderWithProviders(<LoginPage />);
    const box = screen.getByLabelText('Password');
    await userEvent.type(box, 'Secret@123');
    expect(box).toHaveAttribute('type', 'password');
    await userEvent.click(screen.getByRole('button', { name: 'Show password' }));
    expect(box).toHaveAttribute('type', 'text');
    await userEvent.click(screen.getByRole('button', { name: 'Hide password' }));
    expect(box).toHaveAttribute('type', 'password');
  });
});
