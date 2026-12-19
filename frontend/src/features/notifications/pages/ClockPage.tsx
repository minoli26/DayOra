import { useEffect, useState, type FormEvent } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { AlarmClock, BellRing, Pencil, Play, Plus, Repeat, Trash2, Volume2 } from 'lucide-react';
import { Badge, Button, Card, EmptyState, ErrorBanner, Input, Modal, PageHeader, Select, Spinner, Toggle } from '@/components/ui';
import { cn } from '@/lib/cn';
import { formatTime } from '@/lib/format';
import { notificationApi, type Alarm, type AlarmRequest, type AlarmSound } from '../api';
import { playSound, SOUND_LABELS } from '../alarmSound';
import { DAY_LABELS, repeatLabel, untilLabel } from '../utils';

const GUIDE = [
  { icon: AlarmClock, title: 'Alarms for anything', text: 'Wake up, leave for class or take a break. Once, or on the days you choose.' },
  { icon: Volume2, title: 'Where it rings', text: 'In an open DayOra tab. Turn on push notifications to get it when DayOra is closed.' },
  { icon: Repeat, title: 'Switch, do not delete', text: 'Turn an alarm off when you do not need it and on again later.' },
];

const toRequest = ({ label, time, days, sound, urgent, enabled }: Alarm): AlarmRequest =>
  ({ label, time: time.slice(0, 5), days, sound, urgent, enabled });

/** E19-03 - the current time and the user's alarms. */
export function ClockPage() {
  const qc = useQueryClient();
  const [now, setNow] = useState(() => Date.now());
  const [editing, setEditing] = useState<Alarm | 'new' | null>(null);
  const { data: alarms = [], isLoading, error } = useQuery({ queryKey: ['alarms'], queryFn: notificationApi.alarms });
  const refresh = () => qc.invalidateQueries({ queryKey: ['alarms'] });
  const update = useMutation({ mutationFn: (a: Alarm) => notificationApi.updateAlarm(a.id, toRequest(a)), onSuccess: refresh });
  const remove = useMutation({ mutationFn: notificationApi.deleteAlarm, onSuccess: refresh });

  useEffect(() => {
    const t = window.setInterval(() => setNow(Date.now()), 1000);
    return () => window.clearInterval(t);
  }, []);

  const date = new Date(now);
  const next = alarms.flatMap((a) => [a.snoozedUntil, a.enabled ? a.nextAt : null].filter((at): at is string => !!at).map((at) => ({ alarm: a, at })))
    .sort((a, b) => Date.parse(a.at) - Date.parse(b.at)).find((x) => Date.parse(x.at) > now);
  const failure = error ?? update.error ?? remove.error;
  return (
    <div className="space-y-6">
      <PageHeader title="Clock" description="The time now and your alarms." guide={GUIDE}
        actions={<Button icon={<Plus className="h-4 w-4" />} onClick={() => setEditing('new')}>New alarm</Button>} />
      <section className="relative overflow-hidden rounded-3xl bg-gradient-to-br from-teal-700 to-indigo-700 p-6 text-center text-white shadow-glow sm:p-10">
        <div className="pointer-events-none absolute -right-16 -top-20 h-64 w-64 rounded-full bg-white/10 blur-2xl" aria-hidden />
        <p className="relative text-6xl font-extrabold tabular-nums tracking-tight sm:text-8xl" role="timer" aria-label="Current time">
          {formatTime(date)}<span className="ml-2 align-baseline text-2xl font-semibold text-white/80 sm:text-4xl">{String(date.getSeconds()).padStart(2, '0')}</span>
        </p>
        <p className="relative mt-2 text-white/90">{date.toLocaleDateString('en-GB', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' })}</p>
        {next && (
          <p className="relative mt-5 inline-flex max-w-full flex-wrap items-center justify-center gap-x-2 rounded-2xl bg-black/20 px-4 py-2 text-sm font-medium">
            <BellRing className="h-4 w-4" aria-hidden />Next alarm: {next.alarm.label} {untilLabel(next.at, now)}
          </p>
        )}
      </section>
      {failure && <ErrorBanner error={failure} />}
      {isLoading ? <Spinner /> : alarms.length === 0 && !error ? (
        <EmptyState icon={<AlarmClock className="h-6 w-6" />} title="No alarms yet" description="Add one to wake up or start an activity on time." />
      ) : (
        <ul className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {alarms.map((a) => (
            <li key={a.id}>
              <Card className={cn('flex h-full flex-col gap-3', !a.enabled && 'bg-surface-2')}>
                <div className="flex items-start gap-3">
                  <div className="min-w-0 flex-1">
                    <p className={cn('text-4xl font-extrabold tabular-nums tracking-tight', !a.enabled && 'text-muted')}>{a.time.slice(0, 5)}</p>
                    <p className="break-words font-semibold">{a.label}</p>
                  </div>
                  <Toggle label={<span className="sr-only">{a.label} on</span>} checked={a.enabled}
                    onChange={(enabled) => update.mutate({ ...a, enabled })} />
                </div>
                {a.days.length > 0 && (
                  <div className="flex gap-1" role="img" aria-label={`Repeats: ${repeatLabel(a.days)}`}>
                    {DAY_LABELS.map((d, i) => (
                      <span key={d} className={cn('flex h-7 w-7 items-center justify-center rounded-full text-[11px] font-bold', a.days.includes(i + 1) ? 'bg-brand/15 text-brand' : 'text-muted')}>{d[0]}</span>
                    ))}
                  </div>
                )}
                {a.snoozedUntil && <div><Badge tone="brand">Snoozed, rings {untilLabel(a.snoozedUntil, now)}</Badge></div>}
                <div className="mt-auto flex items-center gap-1 border-t border-border/70 pt-2">
                  <p className="flex-1 text-xs text-muted">
                    {repeatLabel(a.days)}{a.enabled ? a.nextAt && `, rings ${untilLabel(a.nextAt, now)}` : ', switched off'}
                  </p>
                  <Button variant="ghost" size="icon" aria-label={`Edit ${a.label}`} onClick={() => setEditing(a)}><Pencil className="h-4 w-4" /></Button>
                  <Button variant="ghost" size="icon" aria-label={`Delete ${a.label}`} onClick={() => remove.mutate(a.id)}><Trash2 className="h-4 w-4" /></Button>
                </div>
              </Card>
            </li>
          ))}
        </ul>
      )}
      {editing && <AlarmForm alarm={editing === 'new' ? undefined : editing} onClose={() => setEditing(null)} />}
    </div>
  );
}

export function AlarmForm({ alarm, onClose }: { alarm?: Alarm; onClose: () => void }) {
  const qc = useQueryClient();
  const [form, setForm] = useState<AlarmRequest>(alarm ? { ...toRequest(alarm), enabled: true }
    : { label: 'Alarm', time: '07:00', days: [], sound: 'CLASSIC', urgent: true, enabled: true });
  const set = (patch: Partial<AlarmRequest>) => setForm((f) => ({ ...f, ...patch }));
  const save = useMutation({
    mutationFn: () => (alarm ? notificationApi.updateAlarm(alarm.id, form) : notificationApi.createAlarm(form)),
    onSuccess: () => { void qc.invalidateQueries({ queryKey: ['alarms'] }); onClose(); },
  });
  const toggleDay = (d: number) => set({ days: form.days.includes(d) ? form.days.filter((x) => x !== d) : [...form.days, d].sort() });
  const submit = (e: FormEvent) => { e.preventDefault(); save.mutate(); };

  return (
    <Modal open onClose={onClose} title={alarm ? 'Edit alarm' : 'New alarm'} footer={(
      <>
        <Button variant="secondary" onClick={onClose}>Cancel</Button>
        <Button type="submit" form="alarm-form" loading={save.isPending}>Save</Button>
      </>
    )}>
      <form id="alarm-form" className="space-y-4" onSubmit={submit}>
        {save.error && <ErrorBanner error={save.error} />}
        <div className="grid gap-3 sm:grid-cols-2">
          <Input label="Time" type="time" required value={form.time} onChange={(e) => set({ time: e.target.value })} />
          <Input label="Label" required maxLength={80} value={form.label} onChange={(e) => set({ label: e.target.value })} />
        </div>
        <div>
          <p className="label" id="alarm-days">Repeat ({repeatLabel(form.days)})</p>
          <div className="flex flex-wrap gap-1.5" role="group" aria-labelledby="alarm-days">
            {DAY_LABELS.map((label, i) => (
              <button key={label} type="button" aria-pressed={form.days.includes(i + 1)} onClick={() => toggleDay(i + 1)}
                className={cn('rounded-lg px-2.5 py-1.5 text-xs font-semibold', form.days.includes(i + 1) ? 'gradient-brand text-brand-fg' : 'bg-surface-2 text-muted')}>
                {label}
              </button>
            ))}
          </div>
        </div>
        <div className="flex items-end gap-2">
          <div className="flex-1">
            <Select label="Sound" value={form.sound} onChange={(e) => set({ sound: e.target.value as AlarmSound })}>
              {(Object.keys(SOUND_LABELS) as AlarmSound[]).map((s) => <option key={s} value={s}>{SOUND_LABELS[s]}</option>)}
            </Select>
          </div>
          <Button variant="secondary" icon={<Play className="h-4 w-4" />} onClick={() => playSound(form.sound)}>Try</Button>
        </div>
        <Toggle label="Urgent" description="Also notify me during quiet hours" checked={form.urgent} onChange={(urgent) => set({ urgent })} />
      </form>
    </Modal>
  );
}
