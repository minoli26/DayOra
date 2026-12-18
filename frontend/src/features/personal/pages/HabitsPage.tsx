import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Check, Flame, Pencil, Plus, Sprout, Trophy } from 'lucide-react';
import { Button, Card, ConfirmDialog, EmptyState, ErrorBanner, Input, Modal, PageHeader, Spinner } from '@/components/ui';
import { cn } from '@/lib/cn';
import { formatDate, isoDate } from '@/lib/format';
import { HABIT_COLORS, personalApi, type Habit } from '../api';

const WEEKS = 12;

function HabitModal({ open, habit, onClose }: { open: boolean; habit?: Habit; onClose: () => void }) {
  const qc = useQueryClient();
  const init = () => ({ name: habit?.name ?? '', color: habit?.color ?? HABIT_COLORS[0], target: String(habit?.targetPerWeek ?? 7) });
  const [form, setForm] = useState(init);
  const [key, setKey] = useState<string | null>(null);
  const k = open ? habit?.id ?? 'new' : null;
  if (k !== key) { setKey(k); setForm(init()); }
  const [deleting, setDeleting] = useState(false);
  const done = () => { qc.invalidateQueries({ queryKey: ['personal', 'habits'] }); onClose(); };
  const save = useMutation({
    mutationFn: () => {
      const req = { name: form.name.trim(), color: form.color, targetPerWeek: Number(form.target) };
      return habit ? personalApi.updateHabit(habit.id, req) : personalApi.createHabit(req);
    },
    onSuccess: done,
  });
  const remove = useMutation({ mutationFn: () => personalApi.removeHabit(habit!.id), onSuccess: () => { setDeleting(false); done(); } });
  const targetBad = !(Number(form.target) >= 1 && Number(form.target) <= 7);
  return (
    <>
      <Modal open={open} onClose={onClose} size="sm" title={habit ? 'Edit habit' : 'New habit'}
             footer={<>
               {habit && <Button variant="ghost" className="mr-auto text-danger" onClick={() => setDeleting(true)}>Delete</Button>}
               <Button variant="secondary" onClick={onClose}>Cancel</Button>
               <Button onClick={() => save.mutate()} disabled={!form.name.trim() || targetBad} loading={save.isPending}>Save</Button>
             </>}>
        <div className="flex flex-col gap-4">
          <ErrorBanner error={save.error} />
          <Input label="Habit" value={form.name} maxLength={80} onChange={(e) => setForm({ ...form, name: e.target.value })} placeholder="Drink 2 litres of water" />
          <Input label="Days per week" type="number" min="1" max="7" value={form.target} onChange={(e) => setForm({ ...form, target: e.target.value })} error={targetBad ? '1 - 7' : undefined} />
          <div className="flex gap-2">
            {HABIT_COLORS.map((c) => (
              <button key={c} type="button" aria-label={`Colour ${c}`} aria-pressed={form.color === c} onClick={() => setForm({ ...form, color: c })}
                      className={cn('h-7 w-7 rounded-full ring-offset-2', form.color === c && 'ring-2 ring-brand')} style={{ background: c }} />
            ))}
          </div>
        </div>
      </Modal>
      <ConfirmDialog open={deleting} title="Delete habit?" message="All check-ins are deleted too." loading={remove.isPending}
                     onCancel={() => setDeleting(false)} onConfirm={() => remove.mutate()} />
    </>
  );
}

const DAY_LABELS = ['Mon', '', 'Wed', '', 'Fri', '', 'Sun'];

/**
 * 12-week check-in grid: each square is one day, one column per week (Monday on top, this week on the right).
 * A coloured square means the habit was done that day; today has an outline.
 */
function HabitGrid({ habit, today }: { habit: Habit; today: Date }) {
  const set = new Set(habit.checkins);
  const end = new Date(today);
  end.setDate(end.getDate() + (6 - ((end.getDay() + 6) % 7)));
  const start = new Date(end);
  start.setDate(start.getDate() - WEEKS * 7 + 1);
  const weeks: Date[][] = [];
  for (let w = 0; w < WEEKS; w++) {
    weeks.push(Array.from({ length: 7 }, (_, i) => { const d = new Date(start); d.setDate(start.getDate() + w * 7 + i); return d; }));
  }
  const t = isoDate(today);
  return (
    <div className="flex flex-col gap-2">
      <div className="flex items-center justify-between text-xs text-muted">
        <span>Last {WEEKS} weeks - each square is one day</span>
        <span className="flex items-center gap-1.5">
          <span className="h-3 w-3 rounded-sm bg-surface-2 ring-1 ring-inset ring-border" aria-hidden /> Missed
          <span className="ml-2 h-3 w-3 rounded-sm" style={{ background: habit.color }} aria-hidden /> Done
        </span>
      </div>
      <div className="flex gap-1" role="img" aria-label={`${habit.name}: ${habit.checkins.length} check-ins in the last ${WEEKS} weeks`}>
        <div className="mr-1 flex flex-col gap-1 text-[10px] leading-3 text-muted" aria-hidden>
          {DAY_LABELS.map((l, i) => <span key={i} className="h-3">{l}</span>)}
        </div>
        {weeks.map((w, i) => (
          <div key={i} className="flex flex-col gap-1">
            {w.map((d) => {
              const key = isoDate(d);
              const future = key > t;
              return <span key={key} title={`${formatDate(d, { weekday: 'short', day: 'numeric', month: 'short' })}${set.has(key) ? ' - done' : future ? '' : ' - missed'}`}
                           className={cn('h-3 w-3 rounded-sm', future ? 'bg-transparent' : !set.has(key) && 'bg-surface-2',
                             key === t && 'ring-2 ring-brand ring-offset-1 ring-offset-surface')}
                           style={set.has(key) ? { background: habit.color } : undefined} />;
            })}
          </div>
        ))}
      </div>
    </div>
  );
}

/** E17-04: daily check-ins with current and best streaks. */
export function HabitsPage() {
  const qc = useQueryClient();
  const habits = useQuery({ queryKey: ['personal', 'habits'], queryFn: personalApi.habits });
  const [editing, setEditing] = useState<{ h?: Habit } | null>(null);
  const today = new Date();
  const check = useMutation({ mutationFn: (h: Habit) => personalApi.check(h.id, isoDate(today), !h.doneToday), onSuccess: () => qc.invalidateQueries({ queryKey: ['personal', 'habits'] }) });
  return (
    <div>
      <PageHeader title="Habits" description="Check in every day and keep the streak going."
                  actions={<Button icon={<Plus className="h-4 w-4" />} onClick={() => setEditing({})}>New habit</Button>} />
      <ErrorBanner error={habits.error ?? check.error} />
      {habits.isLoading ? <Spinner /> : (habits.data ?? []).length === 0 ? (
        <EmptyState icon={<Sprout className="h-6 w-6" />} title="No habits yet" description="Start with one small thing you want to do most days." />
      ) : (
        <div className="grid gap-4 lg:grid-cols-2">
          {habits.data!.map((h) => (
            <Card key={h.id} className="flex flex-col gap-4 p-5">
              <div className="flex items-start gap-3">
                <button type="button" onClick={() => check.mutate(h)} aria-pressed={h.doneToday} aria-label={h.doneToday ? `Undo today's check-in for ${h.name}` : `Check in ${h.name} for today`}
                        className={cn('flex h-10 w-10 shrink-0 items-center justify-center rounded-full border-2 transition-colors', h.doneToday ? 'text-white' : 'border-border text-muted hover:border-brand')}
                        style={h.doneToday ? { background: h.color, borderColor: h.color } : undefined}>
                  <Check className="h-5 w-5" />
                </button>
                <div className="min-w-0 flex-1">
                  <h3 className="font-semibold">{h.name}</h3>
                  <p className="text-xs text-muted">{h.thisWeek} of {h.targetPerWeek} this week</p>
                </div>
                <Button variant="ghost" size="icon" aria-label={`Edit ${h.name}`} onClick={() => setEditing({ h })}><Pencil className="h-4 w-4" /></Button>
              </div>
              <div className="flex gap-6 text-sm">
                <span className="flex items-center gap-1.5"><Flame className="h-4 w-4 text-warning" aria-hidden /><span className="font-semibold">{h.currentStreak}</span> day streak</span>
                <span className="flex items-center gap-1.5 text-muted"><Trophy className="h-4 w-4" aria-hidden />Best {h.bestStreak}</span>
              </div>
              <HabitGrid habit={h} today={today} />
            </Card>
          ))}
        </div>
      )}
      <HabitModal open={editing !== null} habit={editing?.h} onClose={() => setEditing(null)} />
    </div>
  );
}
