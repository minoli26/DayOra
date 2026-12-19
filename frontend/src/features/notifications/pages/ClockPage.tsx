import { useEffect, useState, type FormEvent } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { AlarmClock, Pencil, Play, Plus, Trash2 } from 'lucide-react';
import { Badge, Button, Card, EmptyState, ErrorBanner, Input, Modal, PageHeader, Select, Spinner, Toggle } from '@/components/ui';
import { cn } from '@/lib/cn';
import { notificationApi, type Alarm, type AlarmRequest, type AlarmSound } from '../api';
import { playSound, SOUND_LABELS } from '../alarmSound';
import { DAY_LABELS, repeatLabel, untilLabel } from '../utils';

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
  const failure = error ?? update.error ?? remove.error;
  return (
    <div className="space-y-6">
      <PageHeader title="Clock" description="Alarms ring in an open DayOra tab. Turn on push notifications to get them when it is closed."
        actions={<Button icon={<Plus className="h-4 w-4" />} onClick={() => setEditing('new')}>New alarm</Button>} />
      <Card className="text-center">
        <p className="text-5xl font-semibold tabular-nums sm:text-7xl" role="timer" aria-label="Current time">
          {date.toLocaleTimeString('en-GB')}
        </p>
        <p className="mt-2 text-muted">{date.toLocaleDateString('en-GB', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' })}</p>
      </Card>
      {failure && <ErrorBanner error={failure} />}
      {isLoading ? <Spinner /> : alarms.length === 0 && !error ? (
        <EmptyState icon={<AlarmClock className="h-6 w-6" />} title="No alarms yet" description="Add one to wake up or start an activity on time." />
      ) : (
        <ul className="grid gap-3 md:grid-cols-2">
          {alarms.map((a) => (
            <li key={a.id}>
              <Card className={cn('flex items-center gap-3', !a.enabled && 'opacity-60')}>
                <div className="min-w-0 flex-1">
                  <p className="text-3xl font-semibold tabular-nums">{a.time.slice(0, 5)}</p>
                  <p className="truncate text-sm font-medium">{a.label}</p>
                  <p className="text-xs text-muted">
                    {repeatLabel(a.days)}{a.enabled && a.nextAt && ` - rings ${untilLabel(a.nextAt, now)}`}
                  </p>
                  {a.snoozedUntil && <Badge tone="brand">Snoozed, rings {untilLabel(a.snoozedUntil, now)}</Badge>}
                </div>
                <Toggle label={<span className="sr-only">{a.label} on</span>} checked={a.enabled}
                  onChange={(enabled) => update.mutate({ ...a, enabled })} />
                <Button variant="ghost" size="icon" aria-label={`Edit ${a.label}`} onClick={() => setEditing(a)}><Pencil className="h-4 w-4" /></Button>
                <Button variant="ghost" size="icon" aria-label={`Delete ${a.label}`} onClick={() => remove.mutate(a.id)}><Trash2 className="h-4 w-4" /></Button>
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
