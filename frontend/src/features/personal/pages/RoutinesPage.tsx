import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowDown, ArrowUp, Plus, Repeat, Sun, Trash2 } from 'lucide-react';
import { Badge, Button, Card, CardHeader, ConfirmDialog, EmptyState, ErrorBanner, Input, Modal, PageHeader, ProgressBar, Select, Spinner, Toggle } from '@/components/ui';
import { cn } from '@/lib/cn';
import { DAY_NAMES, TIME_LABEL, personalApi, type Routine, type TimeOfDay } from '../api';

function RoutineModal({ open, routine, onClose }: { open: boolean; routine?: Routine; onClose: () => void }) {
  const qc = useQueryClient();
  const init = () => ({ name: routine?.name ?? '', timeOfDay: (routine?.timeOfDay ?? 'MORNING') as TimeOfDay, days: routine?.days ?? [1, 2, 3, 4, 5, 6, 7], steps: routine?.steps.map((s) => s.title) ?? [''], duration: String(routine?.durationMinutes ?? 15), active: routine?.active ?? true });
  const [form, setForm] = useState(init);
  const [key, setKey] = useState<string | null>(null);
  const k = open ? routine?.id ?? 'new' : null;
  if (k !== key) { setKey(k); setForm(init()); }
  const [deleting, setDeleting] = useState(false);
  const done = () => { qc.invalidateQueries({ queryKey: ['personal'] }); onClose(); };
  const steps = form.steps.map((s) => s.trim()).filter(Boolean);
  const durationBad = !(Number(form.duration) >= 1 && Number(form.duration) <= 600);
  const save = useMutation({
    mutationFn: () => {
      const req = { name: form.name.trim(), timeOfDay: form.timeOfDay, days: form.days, steps, durationMinutes: Number(form.duration), active: form.active };
      return routine ? personalApi.updateRoutine(routine.id, req) : personalApi.createRoutine(req);
    },
    onSuccess: done,
  });
  const remove = useMutation({ mutationFn: () => personalApi.removeRoutine(routine!.id), onSuccess: () => { setDeleting(false); done(); } });
  const setStep = (i: number, v: string) => setForm({ ...form, steps: form.steps.map((s, j) => (j === i ? v : s)) });
  const moveStep = (i: number, d: -1 | 1) => {
    const next = [...form.steps];
    [next[i], next[i + d]] = [next[i + d], next[i]];
    setForm({ ...form, steps: next });
  };
  const toggleDay = (d: number) => setForm({ ...form, days: form.days.includes(d) ? form.days.filter((x) => x !== d) : [...form.days, d].sort() });
  return (
    <>
      <Modal open={open} onClose={onClose} title={routine ? 'Edit routine' : 'New routine'}
             footer={<>
               {routine && <Button variant="ghost" className="mr-auto text-danger" onClick={() => setDeleting(true)}>Delete</Button>}
               <Button variant="secondary" onClick={onClose}>Cancel</Button>
               <Button onClick={() => save.mutate()} disabled={!form.name.trim() || steps.length === 0 || form.days.length === 0 || durationBad} loading={save.isPending}>Save</Button>
             </>}>
        <div className="flex flex-col gap-4">
          <ErrorBanner error={save.error} />
          <div className="grid grid-cols-3 gap-3">
            <Input label="Name" value={form.name} maxLength={100} onChange={(e) => setForm({ ...form, name: e.target.value })} placeholder="Morning routine" />
            <Select label="Time of day" value={form.timeOfDay} onChange={(e) => setForm({ ...form, timeOfDay: e.target.value as TimeOfDay })}>
              {(Object.keys(TIME_LABEL) as TimeOfDay[]).map((t) => <option key={t} value={t}>{TIME_LABEL[t]}</option>)}
            </Select>
            <Input label="Minutes" type="number" min="1" max="600" value={form.duration} onChange={(e) => setForm({ ...form, duration: e.target.value })} error={durationBad ? '1 - 600' : undefined} />
          </div>
          <fieldset>
            <legend className="mb-1.5 text-sm font-medium">Days</legend>
            <div className="flex flex-wrap gap-1.5">
              {DAY_NAMES.map((n, i) => (
                <button key={n} type="button" aria-pressed={form.days.includes(i + 1)} onClick={() => toggleDay(i + 1)}
                        className={cn('rounded-lg border px-3 py-1.5 text-sm', form.days.includes(i + 1) ? 'border-brand bg-brand text-brand-fg' : 'border-border')}>{n}</button>
              ))}
            </div>
          </fieldset>
          <fieldset className="flex flex-col gap-2">
            <legend className="mb-1.5 text-sm font-medium">Steps</legend>
            {form.steps.map((s, i) => (
              <div key={i} className="flex items-center gap-1.5">
                <input aria-label={`Step ${i + 1}`} value={s} maxLength={120} onChange={(e) => setStep(i, e.target.value)}
                       className="flex-1 rounded-lg border border-border bg-surface px-3 py-2 text-sm" placeholder={['Drink water', 'Stretch for 10 minutes', 'Plan the day'][i % 3]} />
                <Button variant="ghost" size="icon" aria-label={`Move step ${i + 1} up`} disabled={i === 0} onClick={() => moveStep(i, -1)}><ArrowUp className="h-4 w-4" /></Button>
                <Button variant="ghost" size="icon" aria-label={`Move step ${i + 1} down`} disabled={i === form.steps.length - 1} onClick={() => moveStep(i, 1)}><ArrowDown className="h-4 w-4" /></Button>
                <Button variant="ghost" size="icon" aria-label={`Remove step ${i + 1}`} disabled={form.steps.length === 1} onClick={() => setForm({ ...form, steps: form.steps.filter((_, j) => j !== i) })}><Trash2 className="h-4 w-4" /></Button>
              </div>
            ))}
            <Button variant="ghost" size="sm" className="self-start" icon={<Plus className="h-4 w-4" />} disabled={form.steps.length >= 20} onClick={() => setForm({ ...form, steps: [...form.steps, ''] })}>Add step</Button>
          </fieldset>
          <Toggle checked={form.active} onChange={(v) => setForm({ ...form, active: v })} label="Active" description="Paused routines do not appear on your days" />
        </div>
      </Modal>
      <ConfirmDialog open={deleting} title="Delete routine?" message="Its history is deleted too." loading={remove.isPending}
                     onCancel={() => setDeleting(false)} onConfirm={() => remove.mutate()} />
    </>
  );
}

/** E17-03: routines with steps, checked off each day they are scheduled. */
export function RoutinesPage() {
  const qc = useQueryClient();
  const today = useQuery({ queryKey: ['personal', 'routines', 'today'], queryFn: () => personalApi.today() });
  const routines = useQuery({ queryKey: ['personal', 'routines'], queryFn: personalApi.routines });
  const [editing, setEditing] = useState<{ r?: Routine } | null>(null);
  const check = useMutation({
    mutationFn: (v: { instanceId: string; stepId: string; done: boolean }) => personalApi.checkStep(v.instanceId, v.stepId, v.done),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['personal', 'routines'] }),
  });
  return (
    <div>
      <PageHeader title="Routines" description="Small steps you repeat, checked off one by one."
                  actions={<Button icon={<Plus className="h-4 w-4" />} onClick={() => setEditing({})}>New routine</Button>} />
      <ErrorBanner error={today.error ?? check.error} />
      <h2 className="mb-3 text-sm font-semibold text-muted">Today</h2>
      {today.isLoading ? <Spinner /> : (today.data ?? []).length === 0 ? (
        <EmptyState icon={<Sun className="h-6 w-6" />} title="No routines today" description="Create a routine and pick the days it runs." />
      ) : (
        <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
          {today.data!.map((r) => (
            <Card key={r.id} className="flex flex-col gap-3 p-5">
              <CardHeader title={r.name} subtitle={TIME_LABEL[r.timeOfDay]} action={r.done ? <Badge tone="success">Done</Badge> : undefined} />
              <ProgressBar value={r.progress} tone={r.done ? 'success' : 'brand'} label={`${r.name} progress`} />
              <ul className="flex flex-col gap-1.5">
                {r.steps.map((s) => (
                  <li key={s.id}>
                    <label className="flex items-center gap-2 text-sm">
                      <input type="checkbox" checked={s.done} onChange={() => check.mutate({ instanceId: r.id, stepId: s.id, done: !s.done })} />
                      <span className={cn(s.done && 'text-muted line-through')}>{s.title}</span>
                    </label>
                  </li>
                ))}
              </ul>
            </Card>
          ))}
        </div>
      )}
      <h2 className="mb-3 mt-8 text-sm font-semibold text-muted">All routines</h2>
      <ul className="flex flex-col gap-2">
        {(routines.data ?? []).map((r) => (
          <li key={r.id}>
            <button type="button" onClick={() => setEditing({ r })} className="flex w-full items-center justify-between gap-3 rounded-xl border border-border bg-surface p-3 text-left hover:ring-1 hover:ring-brand">
              <span className="flex items-center gap-3"><Repeat className="h-4 w-4 text-muted" />
                <span><span className="font-medium">{r.name}</span>
                  <span className="block text-xs text-muted">{TIME_LABEL[r.timeOfDay]}, {r.durationMinutes} min - {r.days.length === 7 ? 'Every day' : r.days.map((d) => DAY_NAMES[d - 1]).join(', ')} - {r.steps.length} steps</span></span></span>
              <span className="flex items-center gap-2">{!r.active && <Badge>Paused</Badge>}<span className="text-xs text-muted">{r.completionRate}% done (30 days)</span></span>
            </button>
          </li>
        ))}
      </ul>
      <RoutineModal open={editing !== null} routine={editing?.r} onClose={() => setEditing(null)} />
    </div>
  );
}
