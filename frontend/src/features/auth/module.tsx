import { Settings } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { UserMenu } from './components/UserMenu';
import { AuthSessionProvider } from './AuthSessionProvider';
import { OnboardingGuard } from './OnboardingGuard';
import { lazyPage } from '@/app/lazyPage';

/** E01 Authentication & user profile. */
const authModule: FeatureModule = {
  id: 'auth',
  publicRoutes: [
    { path: '/login', element: lazyPage(() => import('./pages/LoginPage'), 'LoginPage') },
    { path: '/register', element: lazyPage(() => import('./pages/RegisterPage'), 'RegisterPage') },
    { path: '/forgot-password', element: lazyPage(() => import('./pages/PasswordPages'), 'ForgotPasswordPage') },
    { path: '/reset-password', element: lazyPage(() => import('./pages/PasswordPages'), 'ResetPasswordPage') },
  ],
  standaloneRoutes: [{ path: '/onboarding', element: lazyPage(() => import('./pages/OnboardingPage'), 'OnboardingPage') }],
  routes: [{ path: 'settings', element: lazyPage(() => import('./pages/SettingsPage'), 'SettingsPage') }],
  nav: [{ to: '/settings', label: 'Settings', icon: Settings, order: 900, section: 'account' }],
  headerItems: [{ id: 'user-menu', order: 100, component: UserMenu }],
  providers: [AuthSessionProvider],
  guards: [OnboardingGuard],
};

export default authModule;
