import { useState, type FormEvent } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { Button, ErrorBanner, Input } from '@/components/ui';
import { AuthLayout } from '../components/AuthLayout';
import { authApi } from '../api';
import { compact, validateEmail } from '../validation';

export function LoginPage() {
  const navigate = useNavigate();
  const location = useLocation();
  const from = (location.state as { from?: string } | null)?.from ?? '/';
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [serverError, setServerError] = useState<unknown>(null);
  const [loading, setLoading] = useState(false);

  async function submit(e: FormEvent) {
    e.preventDefault();
    const v = compact({ email: validateEmail(email), password: password ? undefined : 'Password is required' });
    setErrors(v);
    if (Object.keys(v).length) return;
    setLoading(true);
    setServerError(null);
    try {
      const res = await authApi.login(email.trim(), password);
      navigate(res.user.profile.onboardingCompleted ? from : '/onboarding', { replace: true });
    } catch (err) {
      setServerError(err);
    } finally {
      setLoading(false);
    }
  }

  return (
    <AuthLayout
      title="Welcome back"
      subtitle="Log in to see your day, your money and your plans."
      footer={<>New to DayOra? <Link to="/register" className="font-medium text-brand">Create an account</Link></>}
    >
      <form onSubmit={submit} className="flex flex-col gap-4" noValidate>
        <ErrorBanner error={serverError} />
        <Input label="Email" type="email" autoComplete="email" value={email} onChange={(e) => setEmail(e.target.value)} error={errors.email} />
        <Input label="Password" type="password" autoComplete="current-password" value={password}
               onChange={(e) => setPassword(e.target.value)} error={errors.password} />
        <div className="-mt-2 text-right">
          <Link to="/forgot-password" className="text-sm text-brand">Forgot password?</Link>
        </div>
        <Button type="submit" size="lg" loading={loading}>Log in</Button>
      </form>
    </AuthLayout>
  );
}
