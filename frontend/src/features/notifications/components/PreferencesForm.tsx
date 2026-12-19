import { useState } from 'react';
import { ListChecks, Mail, MoonStar } from 'lucide-react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Button, Card, CardHeader, ErrorBanner, Input, Spinner, Toggle } from '@/components/ui';
import { notificationApi, type NotificationPreferences, type TypePreference } from '../api';
import { PushCard } from './PushCard';

const CHANNELS = [['enabled', 'In app'], ['push', 'Push'], ['email', 'Email']] as const;

/** Notification types, channels, quiet hours and the daily summary email (E19-04, E19-06). */
export function PreferencesForm() {
  const { data, error } = useQuery({ queryKey: ['notification-preferences'], queryFn: notificationApi.preferences });
  return (
    <div className="space-y-6">
      <PushCard />
      {error && <ErrorBanner error={error} />}
      {data ? <Form initial={data} /> : !error && <Spinner />}
    </div>
  );
}

function Form({ initial }: { initial: NotificationPreferences }) {
  const qc = useQueryClient();
  const [form, setForm] = useState(initial);
  const set = (patch: Partial<NotificationPreferences>) => setForm((f) => ({ ...f, ...patch }));
  const setType = (type: string, patch: Partial<TypePreference>) =>
    set({ types: form.types.map((t) => (t.type === type ? { ...t, ...patch } : t)) });
  const save = useMutation({
    mutationFn: () => notificationApi.savePreferences(form),
    onSuccess: (p) => { qc.setQueryData(['notification-preferences'], p); setForm(p); },
  });

  return (
    <form className="space-y-6" onSubmit={(e) => { e.preventDefault(); save.mutate(); }}>
      <Card>
        <CardHeader icon={<ListChecks className="h-5 w-5" />} title="What you get" subtitle="Switching off 'In app' stops that type completely." />
        <div className="overflow-x-auto">
          <table className="w-full text-sm">
            <thead>
              <tr className="text-left text-xs text-muted">
                <th scope="col" className="pb-2 font-medium">Type</th>
                {CHANNELS.map(([, label]) => <th key={label} scope="col" className="w-16 pb-2 text-center font-medium">{label}</th>)}
              </tr>
            </thead>
            <tbody className="divide-y divide-border">
              {form.types.map((t) => (
                <tr key={t.type}>
                  <th scope="row" className="py-2.5 pr-2 text-left font-medium">
                    {t.label}<span className="block text-xs font-normal text-muted">{t.description}</span>
                  </th>
                  {CHANNELS.map(([key, label]) => (
                    <td key={key} className="text-center">
                      <input type="checkbox" className="h-4 w-4" aria-label={`${t.label}: ${label}`} checked={t[key] && t.enabled}
                        disabled={key !== 'enabled' && !t.enabled} onChange={(e) => setType(t.type, { [key]: e.target.checked })} />
                    </td>
                  ))}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </Card>
      <Card className="space-y-4">
        <CardHeader icon={<MoonStar className="h-5 w-5" />} title="Quiet hours" subtitle="No push or email. Notifications wait in the app; only urgent alarms ring." />
        <Toggle label="Use quiet hours" checked={form.quietEnabled} onChange={(quietEnabled) => set({ quietEnabled })} />
        {form.quietEnabled && (
          <>
            <Toggle label="Same as my sleep time" description="Follows the sleep times in your profile settings"
              checked={form.quietFollowsSleep} onChange={(quietFollowsSleep) => set({ quietFollowsSleep })} />
            <div className="grid grid-cols-2 gap-3">
              <Input label="From" type="time" required disabled={form.quietFollowsSleep} value={form.quietStart.slice(0, 5)}
                onChange={(e) => set({ quietStart: e.target.value })} />
              <Input label="To" type="time" required disabled={form.quietFollowsSleep} value={form.quietEnd.slice(0, 5)}
                onChange={(e) => set({ quietEnd: e.target.value })} />
            </div>
          </>
        )}
      </Card>
      <Card className="space-y-4">
        <CardHeader icon={<Mail className="h-5 w-5" />} title="Daily summary email" subtitle="Today's plan plus bills and deadlines for the next 7 days." />
        <Toggle label="Send me a summary every day" checked={form.dailySummary} onChange={(dailySummary) => set({ dailySummary })} />
        {form.dailySummary && (
          <Input label="Send at" type="time" required value={form.summaryTime.slice(0, 5)} onChange={(e) => set({ summaryTime: e.target.value })} />
        )}
      </Card>
      {save.error && <ErrorBanner error={save.error} />}
      <div className="flex items-center gap-3">
        <Button type="submit" loading={save.isPending}>Save</Button>
        {save.isSuccess && <p role="status" className="text-sm text-success">Saved</p>}
      </div>
    </form>
  );
}
