import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useQueryClient } from '@tanstack/react-query';
import { Briefcase, Check, GraduationCap, Layers, Moon, Wallet } from 'lucide-react';
import { Button, ErrorBanner, Input, Select } from '@/components/ui';
import { cn } from '@/lib/cn';
import { useAuthStore } from '@/stores/authStore';
import { AREAS, defaultAreasFor, type AreaCode } from '@/app/areas';
import { AuthLayout } from '../components/AuthLayout';
import { authApi, type IncomeType, type OnboardingRequest, type StudyTime, type UserType } from '../api';

const USER_TYPES: { value: UserType; label: string; desc: string; icon: typeof Wallet }[] = [
  { value: 'STUDENT', label: 'Student', desc: 'Lectures, assignments and exams', icon: GraduationCap },
  { value: 'WORKER', label: 'Working', desc: 'Office work, shifts and projects', icon: Briefcase },
  { value: 'BOTH', label: 'Both', desc: 'Studying while working', icon: Layers },
];

const INCOME_TYPES: { value: IncomeType; label: string }[] = [
  { value: 'ALLOWANCE', label: 'Allowance from family' },
  { value: 'SALARY', label: 'Monthly salary' },
  { value: 'PART_TIME', label: 'Part-time pay' },
  { value: 'SCHOLARSHIP', label: 'Scholarship / bursary' },
  { value: 'OTHER', label: 'Other' },
];

const STUDY_TIMES: { value: StudyTime; label: string }[] = [
  { value: 'MORNING', label: 'Morning' },
  { value: 'AFTERNOON', label: 'Afternoon' },
  { value: 'EVENING', label: 'Evening' },
  { value: 'NIGHT', label: 'Night' },
];

const STEPS = ['About you', 'Your areas', 'Money', 'Your day'];

/** E01-06: 4-step wizard (the areas step picks what shows in the menu). Currency defaults to Rs. (LKR); every value can be changed later in Settings. */
export function OnboardingPage() {
  const navigate = useNavigate();
  const qc = useQueryClient();
  const setUser = useAuthStore((s) => s.setUser);
  const name = useAuthStore((s) => s.user?.name);
  const [step, setStep] = useState(0);
  const [form, setForm] = useState<OnboardingRequest>({
    userType: 'STUDENT',
    incomeType: 'ALLOWANCE',
    paydayDay: 1,
    currency: 'LKR',
    sleepStart: '23:00',
    sleepEnd: '06:30',
    preferredStudyTime: 'EVENING',
    areas: defaultAreasFor('STUDENT'),
  });
  const areas = form.areas ?? [];
  const toggleArea = (code: AreaCode) =>
    setForm({ ...form, areas: areas.includes(code) ? areas.filter((a) => a !== code) : [...areas, code] });
  const [error, setError] = useState<unknown>(null);
  const [saving, setSaving] = useState(false);

  async function finish() {
    setSaving(true);
    setError(null);
    try {
      const user = await authApi.completeOnboarding(form);
      setUser(user);
      qc.setQueryData(['me'], user);
      navigate('/', { replace: true });
    } catch (err) {
      setError(err);
    } finally {
      setSaving(false);
    }
  }

  return (
    <AuthLayout title={`Welcome${name ? `, ${name.split(' ')[0]}` : ''}!`} subtitle="Four quick questions so DayOra fits your life.">
      <ol className="mb-6 flex gap-2" aria-label="Progress">
        {STEPS.map((s, i) => (
          <li key={s} className="flex-1">
            <div className={cn('h-1.5 rounded-full', i <= step ? 'bg-brand' : 'bg-surface-2')} />
            <p className={cn('mt-1 text-xs', i === step ? 'font-medium text-fg' : 'text-muted')}>{s}</p>
          </li>
        ))}
      </ol>
      <ErrorBanner error={error} />

      {step === 0 && (
        <fieldset className="flex flex-col gap-2">
          <legend className="label mb-2">I am mostly...</legend>
          {USER_TYPES.map((t) => {
            const Icon = t.icon;
            const active = form.userType === t.value;
            return (
              <button key={t.value} type="button" onClick={() => setForm({ ...form, userType: t.value, areas: defaultAreasFor(t.value) })} aria-pressed={active}
                      className={cn('flex items-center gap-3 rounded-xl border p-3 text-left transition-colors',
                        active ? 'border-brand bg-brand/5' : 'border-border hover:bg-surface-2')}>
                <Icon className={cn('h-5 w-5', active ? 'text-brand' : 'text-muted')} />
                <span>
                  <span className="block text-sm font-medium">{t.label}</span>
                  <span className="block text-xs text-muted">{t.desc}</span>
                </span>
              </button>
            );
          })}
        </fieldset>
      )}

      {step === 1 && (
        <fieldset className="flex flex-col gap-2">
          <legend className="label mb-1">What will you use DayOra for?</legend>
          <p className="mb-2 text-xs text-muted">Only these show in your menu. You can change this any time in Settings.</p>
          {AREAS.map((a) => {
            const Icon = a.icon;
            const active = areas.includes(a.code);
            return (
              <button key={a.code} type="button" onClick={() => toggleArea(a.code)} aria-pressed={active}
                      className={cn('flex items-center gap-3 rounded-xl border p-3 text-left transition-colors',
                        active ? 'border-brand bg-brand/5' : 'border-border hover:bg-surface-2')}>
                <span className={cn('flex h-9 w-9 shrink-0 items-center justify-center rounded-lg', a.tile)}><Icon className="h-5 w-5" /></span>
                <span className="flex-1">
                  <span className="block text-sm font-medium">{a.label}</span>
                  <span className="block text-xs text-muted">{a.tagline}</span>
                </span>
                <span className={cn('flex h-5 w-5 items-center justify-center rounded-md border',
                  active ? 'border-brand bg-brand text-brand-fg' : 'border-border')}>
                  {active && <Check className="h-3.5 w-3.5" />}
                </span>
              </button>
            );
          })}
          {areas.length === 0 && <p className="text-xs text-danger">Pick at least one.</p>}
        </fieldset>
      )}

      {step === 2 && (
        <div className="flex flex-col gap-4">
          <Select label="Main income" value={form.incomeType}
                  onChange={(e) => setForm({ ...form, incomeType: e.target.value as IncomeType })}>
            {INCOME_TYPES.map((t) => <option key={t.value} value={t.value}>{t.label}</option>)}
          </Select>
          <Input label="Payday / allowance day of the month" type="number" min={1} max={31} value={form.paydayDay ?? ''}
                 onChange={(e) => setForm({ ...form, paydayDay: e.target.value ? Number(e.target.value) : null })}
                 hint="Used to work out how much is safe to spend until money comes in." />
          <Input label="Currency" value="Rs. (LKR)" disabled hint="Sri Lankan Rupees" />
        </div>
      )}

      {step === 3 && (
        <div className="flex flex-col gap-4">
          <div className="flex items-center gap-2 text-sm text-muted"><Moon className="h-4 w-4" /> Sleep window</div>
          <div className="grid grid-cols-2 gap-3">
            <Input label="Usually sleep at" type="time" value={form.sleepStart ?? ''}
                   onChange={(e) => setForm({ ...form, sleepStart: e.target.value || null })} />
            <Input label="Wake up at" type="time" value={form.sleepEnd ?? ''}
                   onChange={(e) => setForm({ ...form, sleepEnd: e.target.value || null })} />
          </div>
          <Select label="Best time to study or focus" value={form.preferredStudyTime ?? ''}
                  onChange={(e) => setForm({ ...form, preferredStudyTime: (e.target.value || null) as StudyTime | null })}>
            {STUDY_TIMES.map((t) => <option key={t.value} value={t.value}>{t.label}</option>)}
          </Select>
        </div>
      )}

      <div className="mt-6 flex justify-between gap-2">
        <Button variant="ghost" onClick={() => setStep(step - 1)} disabled={step === 0}>Back</Button>
        {step < STEPS.length - 1 ? (
          <Button onClick={() => setStep(step + 1)} disabled={step === 1 && areas.length === 0}>Continue</Button>
        ) : (
          <Button onClick={finish} loading={saving}>Finish</Button>
        )}
      </div>
    </AuthLayout>
  );
}
