import { useEffect, useState, type FormEvent } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Button, Card, CardHeader, ErrorBanner, Input, PageHeader, Segmented, Select, Spinner, Toggle } from '@/components/ui';
import { ApiError } from '@/lib/api';
import { useAuthStore } from '@/stores/authStore';
import { useThemeStore } from '@/stores/themeStore';
import { AREAS, ALL_AREA_CODES, type AreaCode } from '@/app/areas';
import { authApi, type IncomeType, type ProfileUpdate, type StudyTime, type ThemePref, type UserType } from '../api';
import { validatePassword } from '../validation';

/** E01-07: profile, preferences, theme and password. */
export function SettingsPage() {
  const qc = useQueryClient();
  const setUser = useAuthStore((s) => s.setUser);
  const setTheme = useThemeStore((s) => s.setTheme);
  const { data: user, isLoading } = useQuery({ queryKey: ['me'], queryFn: authApi.me });
  const [form, setForm] = useState<ProfileUpdate>({});
  const [saved, setSaved] = useState(false);

  useEffect(() => {
    if (user) setForm({ name: user.name, ...user.profile });
  }, [user]);

  const save = useMutation({
    mutationFn: (update: ProfileUpdate) => authApi.updateProfile(update),
    onSuccess: (u) => {
      qc.setQueryData(['me'], u);
      setUser(u);
      setSaved(true);
      window.setTimeout(() => setSaved(false), 2500);
    },
  });

  if (isLoading || !user) return <Spinner />;

  const update = (patch: ProfileUpdate) => setForm((f) => ({ ...f, ...patch }));
  const changeTheme = (theme: ThemePref) => {
    update({ theme });
    setTheme(theme.toLowerCase() as 'light' | 'dark' | 'system');
    save.mutate({ theme });
  };

  const areas = form.areas?.length ? form.areas : ALL_AREA_CODES;
  const toggleArea = (code: AreaCode, on: boolean) => {
    const next = on ? [...areas, code] : areas.filter((a) => a !== code);
    if (next.length === 0) return; // keep at least one area
    update({ areas: next });
    save.mutate({ areas: next });
  };

  return (
    <div className="flex flex-col gap-4">
      <PageHeader title="Settings" description="Your profile and how DayOra works for you." />

      <Card id="areas">
        <CardHeader title="Your areas" subtitle="Switch off what you don't use; it disappears from the menu and the Today page. Your data is kept." />
        <div className="flex flex-col gap-3">
          {AREAS.map((a) => (
            <Toggle key={a.code} label={a.label} description={a.tagline} checked={areas.includes(a.code)}
                    onChange={(v) => toggleArea(a.code, v)} />
          ))}
        </div>
      </Card>

      <Card>
        <CardHeader title="Appearance" />
        <Segmented<ThemePref> label="Theme" value={form.theme ?? 'SYSTEM'} onChange={changeTheme}
                              options={[{ value: 'LIGHT', label: 'Light' }, { value: 'DARK', label: 'Dark' }, { value: 'SYSTEM', label: 'System' }]} />
      </Card>

      <Card>
        <CardHeader title="Profile" subtitle={user.email} />
        <form className="grid gap-4 sm:grid-cols-2" onSubmit={(e) => { e.preventDefault(); save.mutate(form); }}>
          <Input label="Name" value={form.name ?? ''} onChange={(e) => update({ name: e.target.value })} />
          <Select label="I am" value={form.userType ?? ''} onChange={(e) => update({ userType: e.target.value as UserType })}>
            <option value="STUDENT">Student</option>
            <option value="WORKER">Working</option>
            <option value="BOTH">Studying and working</option>
          </Select>
          <Select label="Main income" value={form.incomeType ?? ''} onChange={(e) => update({ incomeType: e.target.value as IncomeType })}>
            <option value="ALLOWANCE">Allowance</option>
            <option value="SALARY">Salary</option>
            <option value="PART_TIME">Part-time pay</option>
            <option value="SCHOLARSHIP">Scholarship</option>
            <option value="OTHER">Other</option>
          </Select>
          <Input label="Payday (day of month)" type="number" min={1} max={31} value={form.paydayDay ?? ''}
                 onChange={(e) => update({ paydayDay: e.target.value ? Number(e.target.value) : null })} />
          <Input label="Sleep at" type="time" value={form.sleepStart?.slice(0, 5) ?? ''} onChange={(e) => update({ sleepStart: e.target.value })} />
          <Input label="Wake up at" type="time" value={form.sleepEnd?.slice(0, 5) ?? ''} onChange={(e) => update({ sleepEnd: e.target.value })} />
          <Select label="Preferred study time" value={form.preferredStudyTime ?? ''}
                  onChange={(e) => update({ preferredStudyTime: e.target.value as StudyTime })}>
            <option value="MORNING">Morning</option>
            <option value="AFTERNOON">Afternoon</option>
            <option value="EVENING">Evening</option>
            <option value="NIGHT">Night</option>
          </Select>
          <Input label="Currency" value="Rs. (LKR)" disabled />
          <div className="flex flex-col gap-3 sm:col-span-2">
            <Toggle label="Budget alerts" description="At 50%, 80% and 100% of a budget"
                    checked={Boolean(form.notifyBudgetAlerts)} onChange={(v) => update({ notifyBudgetAlerts: v })} />
            <Toggle label="Bill reminders" description="Before recurring payments are due"
                    checked={Boolean(form.notifyBillReminders)} onChange={(v) => update({ notifyBillReminders: v })} />
            <Toggle label="Email notifications" description="Also send important reminders by email"
                    checked={Boolean(form.notifyEmail)} onChange={(v) => update({ notifyEmail: v })} />
          </div>
          <div className="flex items-center gap-3 sm:col-span-2">
            <Button type="submit" loading={save.isPending}>Save changes</Button>
            {saved && <span className="text-sm text-success">Saved</span>}
          </div>
          {save.error && <div className="sm:col-span-2"><ErrorBanner error={save.error} /></div>}
        </form>
      </Card>

      <ChangePasswordCard />
    </div>
  );
}

function ChangePasswordCard() {
  const [current, setCurrent] = useState('');
  const [next, setNext] = useState('');
  const [errors, setErrors] = useState<Record<string, string | undefined>>({});
  const [done, setDone] = useState(false);
  const mutation = useMutation({
    mutationFn: () => authApi.changePassword(current, next),
    onSuccess: () => {
      setDone(true);
      setCurrent('');
      setNext('');
    },
    onError: (err) => {
      if (err instanceof ApiError && err.code === 'WRONG_PASSWORD') setErrors({ current: err.message });
    },
  });

  function submit(e: FormEvent) {
    e.preventDefault();
    const v = { current: current ? undefined : 'Enter your current password', next: validatePassword(next) };
    setErrors(v);
    setDone(false);
    if (!v.current && !v.next) mutation.mutate();
  }

  return (
    <Card>
      <CardHeader title="Change password" subtitle="Other devices will be signed out." />
      <form onSubmit={submit} className="grid gap-4 sm:grid-cols-2" noValidate>
        <Input label="Current password" type="password" autoComplete="current-password" value={current}
               onChange={(e) => setCurrent(e.target.value)} error={errors.current} />
        <Input label="New password" type="password" autoComplete="new-password" value={next}
               onChange={(e) => setNext(e.target.value)} error={errors.next} hint="At least 8 characters" />
        <div className="flex items-center gap-3 sm:col-span-2">
          <Button type="submit" variant="secondary" loading={mutation.isPending}>Update password</Button>
          {done && <span role="status" className="text-sm text-success">Password updated. Other devices are signed out.</span>}
        </div>
        {mutation.isError && !errors.current && <div className="sm:col-span-2"><ErrorBanner error={mutation.error} /></div>}
      </form>
    </Card>
  );
}
