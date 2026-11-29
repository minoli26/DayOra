import { useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Button, ErrorBanner, Input } from '@/components/ui';
import { ApiError } from '@/lib/api';
import { AuthLayout } from '../components/AuthLayout';
import { authApi } from '../api';
import { compact, validateEmail, validatePassword, validateRequired } from '../validation';

export function RegisterPage() {
  const navigate = useNavigate();
  const [form, setForm] = useState({ name: '', email: '', password: '', confirm: '' });
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [serverError, setServerError] = useState<unknown>(null);
  const [loading, setLoading] = useState(false);
  const set = (k: keyof typeof form) => (e: React.ChangeEvent<HTMLInputElement>) => setForm({ ...form, [k]: e.target.value });

  async function submit(e: FormEvent) {
    e.preventDefault();
    const v = compact({
      name: validateRequired(form.name, 'Name'),
      email: validateEmail(form.email),
      password: validatePassword(form.password),
      confirm: form.confirm === form.password ? undefined : 'Passwords do not match',
    });
    setErrors(v);
    if (Object.keys(v).length) return;
    setLoading(true);
    setServerError(null);
    try {
      await authApi.register(form.name.trim(), form.email.trim(), form.password);
      navigate('/onboarding', { replace: true });
    } catch (err) {
      if (err instanceof ApiError && err.fieldErrors.length) setErrors(err.fieldMap());
      else if (err instanceof ApiError && err.code === 'EMAIL_TAKEN') setErrors({ email: err.message });
      else setServerError(err);
    } finally {
      setLoading(false);
    }
  }

  return (
    <AuthLayout
      title="Create your account"
      subtitle="Your data stays private - only you can see it."
      footer={<>Already have an account? <Link to="/login" className="font-medium text-brand">Log in</Link></>}
    >
      <form onSubmit={submit} className="flex flex-col gap-4" noValidate>
        <ErrorBanner error={serverError} />
        <Input label="Name" autoComplete="name" value={form.name} onChange={set('name')} error={errors.name} />
        <Input label="Email" type="email" autoComplete="email" value={form.email} onChange={set('email')} error={errors.email} />
        <Input label="Password" type="password" autoComplete="new-password" value={form.password} onChange={set('password')}
               error={errors.password} hint="At least 8 characters" />
        <Input label="Confirm password" type="password" autoComplete="new-password" value={form.confirm}
               onChange={set('confirm')} error={errors.confirm} />
        <Button type="submit" size="lg" loading={loading}>Create account</Button>
      </form>
    </AuthLayout>
  );
}
