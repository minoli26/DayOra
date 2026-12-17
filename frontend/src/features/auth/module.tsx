import { Settings } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { LoginPage } from './pages/LoginPage';
import { RegisterPage } from './pages/RegisterPage';
import { ForgotPasswordPage, ResetPasswordPage } from './pages/PasswordPages';
import { OnboardingPage } from './pages/OnboardingPage';
import { SettingsPage } from './pages/SettingsPage';
import { UserMenu } from './components/UserMenu';
import { AuthSessionProvider } from './AuthSessionProvider';
import { OnboardingGuard } from './OnboardingGuard';

/** E01 Authentication & user profile. */
const authModule: FeatureModule = {
  id: 'auth',
  publicRoutes: [
    { path: '/login', element: <LoginPage /> },
    { path: '/register', element: <RegisterPage /> },
    { path: '/forgot-password', element: <ForgotPasswordPage /> },
    { path: '/reset-password', element: <ResetPasswordPage /> },
  ],
  standaloneRoutes: [{ path: '/onboarding', element: <OnboardingPage /> }],
  routes: [{ path: 'settings', element: <SettingsPage /> }],
  nav: [{ to: '/settings', label: 'Settings', icon: Settings, order: 900, section: 'account' }],
  headerItems: [{ id: 'user-menu', order: 100, component: UserMenu }],
  providers: [AuthSessionProvider],
  guards: [OnboardingGuard],
};

export default authModule;
