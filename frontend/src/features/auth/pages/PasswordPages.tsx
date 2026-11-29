import { useState, type FormEvent } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { CheckCircle2 } from 'lucide-react';
import { Button, ErrorBanner, Input } from '@/components/ui';
import { AuthLayout } from '../components/AuthLayout';
import { authApi } from '../api';
import { validateEmail, validatePassword } from '../validation';

/** E01-04: request a reset link. The answer is the same whether the email exists or not. */
export function ForgotPasswordPage() {
  const [email, setEmail] = useState('');
  const [error, setError] = useState<string>();
  const [sent, setSent] = useState(false);
  const [loading, setLoading] = useState(false);
  const [serverError, setServerError] = useState<unknown>(null);

  async function submit(e: FormEvent) {
    e.preventDefault();
    const v = validateEmail(email);
    setError(v);
    if (v) return;
    setLoading(true);
    try {
      await authApi.forgotPassword(email.trim());
      setSent(true);
    } catch (err) {
      setServerError(err);
    } finally {
      setLoading(false);
    }
  }

  return (
    <AuthLayout title="Reset your password" subtitle="We will email you a link that works once and expires in 30 minutes."
                footer={<Link to="/login" className="font-medium text-brand">Back to log in</Link>}>
      {sent ? (
        <div className="flex items-start gap-3 rounded-xl bg-success/10 p-4 text-sm">
          <CheckCircle2 className="h-5 w-5 shrink-0 text-success" />
          <p>If an account exists for <strong>{email}</strong>, a reset link is on its way. Check your inbox.</p>
        </div>
      ) : (
        <form onSubmit={submit} className="flex flex-col gap-4" noValidate>
          <ErrorBanner error={serverError} />
          <Input label="Email" type="email" value={email} onChange={(e) => setEmail(e.target.value)} error={error} />
          <Button type="submit" size="lg" loading={loading}>Send reset link</Button>
        </form>
      )}
    </AuthLayout>
  );
}

/** E01-04: set a new password from the emailed link. */
export function ResetPasswordPage() {
  const [params] = useSearchParams();
  const navigate = useNavigate();
  const token = params.get('token') ?? '';
  const [password, setPassword] = useState('');
  const [confirm, setConfirm] = useState('');
  const [errors, setErrors] = useState<Record<string, string | undefined>>({});
  const [serverError, setServerError] = useState<unknown>(null);
  const [loading, setLoading] = useState(false);

  async function submit(e: FormEvent) {
    e.preventDefault();
    const v = { password: validatePassword(password), confirm: confirm === password ? undefined : 'Passwords do not match' };
    setErrors(v);
    if (v.password || v.confirm) return;
    setLoading(true);
    try {
      await authApi.resetPassword(token, password);
      navigate('/login', { replace: true, state: { reset: true } });
    } catch (err) {
      setServerError(err);
    } finally {
      setLoading(false);
    }
  }

  return (
    <AuthLayout title="Choose a new password" footer={<Link to="/forgot-password" className="font-medium text-brand">Request a new link</Link>}>
      {!token ? (
        <ErrorBanner error={new Error('This reset link is missing its token. Request a new link.')} />
      ) : (
        <form onSubmit={submit} className="flex flex-col gap-4" noValidate>
          <ErrorBanner error={serverError} />
          <Input label="New password" type="password" autoComplete="new-password" value={password}
                 onChange={(e) => setPassword(e.target.value)} error={errors.password} hint="At least 8 characters" />
          <Input label="Confirm password" type="password" autoComplete="new-password" value={confirm}
                 onChange={(e) => setConfirm(e.target.value)} error={errors.confirm} />
          <Button type="submit" size="lg" loading={loading}>Save new password</Button>
        </form>
      )}
    </AuthLayout>
  );
}
