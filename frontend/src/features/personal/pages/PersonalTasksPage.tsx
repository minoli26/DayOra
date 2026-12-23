import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Bar, BarChart, CartesianGrid, Legend, Tooltip, XAxis, YAxis } from 'recharts';
import { Bell, CheckCircle2, CheckSquare, Circle, ListChecks, Plus } from 'lucide-react';
import { Badge, Button, ChartCard, ConfirmDialog, EmptyState, ErrorBanner, Input, Modal, PageHeader, Select, Spinner, StatCard, Tabs, Textarea } from '@/components/ui';
import { chartColors } from '@/lib/chartColors';
import { cn } from '@/lib/cn';
import { dayLabel, formatDate } from '@/lib/format';
import { CATEGORY_LABEL, personalApi, type PersonalCategory, type PersonalTask, type TaskView } from '../api';

const REMINDERS = [{ v: '', l: 'No reminder' }, { v: '0', l: 'At the due time' }, { v: '30', l: '30 minutes before' }, { v: '120', l: '2 hours before' }, { v: '1440', l: '1 day before' }];

function TaskModal({ open, task, onClose }: { open: boolean; task?: PersonalTask; onClose: () => void }) {
  const qc = useQueryClient();
  const init = () => ({
    title: task?.title ?? '', notes: task?.notes ?? '', category: (task?.category ?? 'HOME') as PersonalCategory, dueDate: task?.dueDate ?? '',
    dueTime: task?.dueTime?.slice(0, 5) ?? '', reminder: task?.reminderMinutes != null ? String(task.reminderMinutes) : '', estimate: task?.estimateMinutes != null ? String(task.estimateMinutes) : '',
  });
  const [form, setForm] = useState(init);
  const [key, setKey] = useState<string | null>(null);
  const k = open ? task?.id ?? 'new' : null;
  if (k !== key) { setKey(k); setForm(init()); }
  const [deleting, setDeleting] = useState(false);
  const done = () => { qc.invalidateQueries({ queryKey: ['personal'] }); onClose(); };
  const save = useMutation({
    mutationFn: () => {
      const req = { title: form.title.trim(), notes: form.notes || undefined, category: form.category, dueDate: form.dueDate || null, dueTime: form.dueTime || null, reminderMinutes: form.reminder ? Number(form.reminder) : null, estimateMinutes: form.estimate ? Number(form.estimate) : null };
      return task ? personalApi.updateTask(task.id, req) : personalApi.createTask(req);
    },
    onSuccess: done,
  });
  const remove = useMutation({ mutationFn: () => personalApi.removeTask(task!.id), onSuccess: () => { setDeleting(false); done(); } });
  const reminderBad = form.reminder !== '' && !form.dueDate;
  const estimateBad = form.estimate !== '' && !(Number(form.estimate) >= 1 && Number(form.estimate) <= 1440);
  return (
    <>
      <Modal open={open} onClose={onClose} title={task ? 'Edit to-do' : 'New to-do'}
             footer={<>
               {task && <Button variant="ghost" className="mr-auto text-danger" onClick={() => setDeleting(true)}>Delete</Button>}
               <Button variant="secondary" onClick={onClose}>Cancel</Button>
               <Button onClick={() => save.mutate()} disabled={!form.title.trim() || reminderBad || estimateBad} loading={save.isPending}>Save</Button>
             </>}>
        <div className="flex flex-col gap-4">
          <ErrorBanner error={save.error} />
          <Input label="Title" value={form.title} maxLength={150} onChange={(e) => setForm({ ...form, title: e.target.value })} placeholder="Pay the water bill" />
          <div className="grid grid-cols-3 gap-3">
            <Select label="Category" value={form.category} onChange={(e) => setForm({ ...form, category: e.target.value as PersonalCategory })}>
              {(Object.keys(CATEGORY_LABEL) as PersonalCategory[]).map((c) => <option key={c} value={c}>{CATEGORY_LABEL[c]}</option>)}
            </Select>
            <Input label="Due date" type="date" value={form.dueDate} onChange={(e) => setForm({ ...form, dueDate: e.target.value })} />
            <Input label="Time (optional)" type="time" value={form.dueTime} onChange={(e) => setForm({ ...form, dueTime: e.target.value })} disabled={!form.dueDate} />
          </div>
          <div className="grid grid-cols-2 gap-3">
            <Select label="Reminder" value={form.reminder} onChange={(e) => setForm({ ...form, reminder: e.target.value })} error={reminderBad ? 'Set a due date first' : undefined}>
              {REMINDERS.map((r) => <option key={r.v} value={r.v}>{r.l}</option>)}
            </Select>
            <Input label="Takes about (minutes)" type="number" min="1" max="1440" value={form.estimate} onChange={(e) => setForm({ ...form, estimate: e.target.value })} error={estimateBad ? '1 - 1440' : undefined} />
          </div>
          <Textarea label="Notes (optional)" rows={3} value={form.notes} onChange={(e) => setForm({ ...form, notes: e.target.value })} />
        </div>
      </Modal>
      <ConfirmDialog open={deleting} title="Delete to-do?" message="This cannot be undone." loading={remove.isPending}
                     onCancel={() => setDeleting(false)} onConfirm={() => remove.mutate()} />
    </>
  );
}

/** E17-01 / E17-02: personal to-dos with categories, due dates and reminders, plus completed vs pending. */
export function PersonalTasksPage() {
  const qc = useQueryClient();
  const [view, setView] = useState<TaskView>('today');
  const [editing, setEditing] = useState<{ t?: PersonalTask } | null>(null);
  const tasks = useQuery({ queryKey: ['personal', 'tasks', view], queryFn: () => personalApi.tasks(view) });
  const stats = useQuery({ queryKey: ['personal', 'stats'], queryFn: () => personalApi.stats(14) });
  const toggle = useMutation({ mutationFn: (t: PersonalTask) => personalApi.setDone(t.id, !t.done), onSuccess: () => qc.invalidateQueries({ queryKey: ['personal'] }) });
  const c = chartColors();
  const s = stats.data;
  return (
    <div>
      <PageHeader title="Personal to-dos" description="Errands, bills and life admin, with reminders so nothing slips."
                  actions={<Button icon={<Plus className="h-4 w-4" />} onClick={() => setEditing({})}>New to-do</Button>} />
      {s && (
        <div className="mb-6 grid grid-cols-2 gap-3 sm:gap-4 lg:grid-cols-4">
          <StatCard label="Pending" value={s.pending} icon={<Circle className="h-5 w-5" />} />
          <StatCard label="Overdue" value={s.overdue} tone={s.overdue > 0 ? 'danger' : 'default'} />
          <StatCard label="Done this week" value={s.doneThisWeek} icon={<CheckCircle2 className="h-5 w-5" />} tone="success" />
          <StatCard label="Completion (14 days)" value={`${s.completionRate}%`} hint="of to-dos added in the period" />
        </div>
      )}
      <Tabs value={view} onChange={setView} tabs={[{ value: 'today', label: 'Today' }, { value: 'week', label: 'This week' }, { value: 'all', label: 'All pending' }, { value: 'done', label: 'Completed' }]} />
      <ErrorBanner error={tasks.error ?? toggle.error} />
      {tasks.isLoading ? <Spinner /> : (tasks.data ?? []).length === 0 ? (
        <EmptyState icon={<ListChecks className="h-6 w-6" />} title={view === 'done' ? 'Nothing completed yet' : 'All clear'} description={view === 'today' ? 'Nothing due today (overdue to-dos show here too).' : 'Add a to-do to get started.'} />
      ) : (
        <ul className="flex flex-col gap-2">
          {tasks.data!.map((t) => (
            <li key={t.id} className="flex items-center gap-3 rounded-xl border border-border bg-surface p-3">
              <button type="button" aria-label={t.done ? `Mark ${t.title} not done` : `Mark ${t.title} done`} onClick={() => toggle.mutate(t)} className="text-muted hover:text-brand">
                {t.done ? <CheckSquare className="h-5 w-5 text-success" /> : <Circle className="h-5 w-5" />}
              </button>
              <button type="button" className="min-w-0 flex-1 text-left" onClick={() => setEditing({ t })}>
                <span className={cn('block font-medium', t.done && 'text-muted line-through')}>{t.title}</span>
                <span className="flex flex-wrap items-center gap-2 text-xs text-muted">
                  <Badge>{CATEGORY_LABEL[t.category]}</Badge>
                  {t.dueDate && <span className={cn(t.overdue && 'font-medium text-danger')}>{t.overdue ? 'Overdue - ' : ''}{dayLabel(t.dueDate)}{t.dueTime ? ` ${t.dueTime.slice(0, 5)}` : ''}</span>}
                  {t.reminderMinutes != null && !t.done && <Bell className="h-3.5 w-3.5" aria-label="Has a reminder" />}
                  {t.done && t.completedAt && <span>Done {formatDate(t.completedAt, { day: 'numeric', month: 'short' })}</span>}
                </span>
              </button>
            </li>
          ))}
        </ul>
      )}
      {s && (
        <div className="mt-6">
          <ChartCard title="Completed vs added per day" subtitle="Last 14 days">
            <BarChart data={s.days.map((d) => ({ day: formatDate(d.date, { day: 'numeric', month: 'short' }), Added: d.added, Completed: d.completed }))}>
              <CartesianGrid strokeDasharray="3 3" stroke={c.grid} vertical={false} />
              <XAxis dataKey="day" stroke={c.muted} fontSize={12} />
              <YAxis stroke={c.muted} fontSize={12} allowDecimals={false} />
              <Tooltip />
              <Legend />
              <Bar dataKey="Added" fill={c.muted} radius={[6, 6, 0, 0]} />
              <Bar dataKey="Completed" fill={c.success} radius={[6, 6, 0, 0]} />
            </BarChart>
          </ChartCard>
        </div>
      )}
      <TaskModal open={editing !== null} task={editing?.t} onClose={() => setEditing(null)} />
    </div>
  );
}
