import { useEffect, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Pencil, Play, Square, Timer } from 'lucide-react';
import { Button, Card, CardHeader, ConfirmDialog, EmptyState, ErrorBanner, Input, Modal, Select, Spinner } from '@/components/ui';
import { formatDate, formatTime, isoToLocalInput, localInputToIso } from '@/lib/format';
import { workApi } from '@/features/work/api';
import { elapsed, hoursText, workTimeApi, type TimeEntry } from '../api';

function useNow(active: boolean) {
  const [now, setNow] = useState(() => Date.now());
  useEffect(() => {
    if (!active) return undefined;
    const t = window.setInterval(() => setNow(Date.now()), 1000);
    return () => window.clearInterval(t);
  }, [active]);
  return now;
}

/** Start / stop timer against a task or project; only one can run at a time (E16-03). */
export function TimerCard() {
  const qc = useQueryClient();
  const running = useQuery({ queryKey: ['work-time', 'running'], queryFn: workTimeApi.running });
  const openTasks = useQuery({ queryKey: ['work', 'tasks', { open: true }], queryFn: () => workApi.tasks({ sort: 'due' }) });
  const [taskId, setTaskId] = useState('');
  const [description, setDescription] = useState('');
  const now = useNow(Boolean(running.data));
  const refresh = () => { qc.invalidateQueries({ queryKey: ['work-time'] }); };
  const start = useMutation({ mutationFn: () => workTimeApi.start({ taskId: taskId || null, description: description || undefined }), onSuccess: () => { setDescription(''); refresh(); } });
  const stop = useMutation({ mutationFn: workTimeApi.stop, onSuccess: refresh });
  const r = running.data;
  return (
    <Card className="p-5">
      <CardHeader title="Timer" icon={<Timer className="h-5 w-5" />} />
      <ErrorBanner error={start.error ?? stop.error} />
      {r ? (
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div>
            <p className="font-mono text-3xl font-bold tabular-nums" aria-live="off" aria-label="Elapsed time">{elapsed(r.startedAt, now)}</p>
            <p className="text-sm text-muted">{r.task?.title ?? r.description ?? 'Untitled work'}{r.project ? ` - ${r.project.name}` : ''}</p>
          </div>
          <Button variant="danger" icon={<Square className="h-4 w-4" />} onClick={() => stop.mutate()} loading={stop.isPending}>Stop</Button>
        </div>
      ) : (
        <form className="grid items-end gap-3 md:grid-cols-[1fr_1fr_auto]" onSubmit={(e) => { e.preventDefault(); start.mutate(); }}>
          <Select label="Task" value={taskId} onChange={(e) => setTaskId(e.target.value)}>
            <option value="">No task</option>
            {(openTasks.data ?? []).filter((t) => t.status !== 'DONE').map((t) => <option key={t.id} value={t.id}>{t.title}{t.project ? ` (${t.project.name})` : ''}</option>)}
          </Select>
          <Input label="What are you working on?" value={description} maxLength={200} onChange={(e) => setDescription(e.target.value)} />
          <Button type="submit" icon={<Play className="h-4 w-4" />} loading={start.isPending} disabled={!taskId && !description.trim()}>Start</Button>
        </form>
      )}
    </Card>
  );
}

/** Add or correct a time entry by hand (E16-03). */
export function EntryModal({ open, entry, onClose }: { open: boolean; entry?: TimeEntry; onClose: () => void }) {
  const qc = useQueryClient();
  const openTasks = useQuery({ queryKey: ['work', 'tasks', { open: true }], queryFn: () => workApi.tasks({ sort: 'due' }), enabled: open });
  const init = () => ({
    taskId: entry?.task?.id ?? '', description: entry?.description ?? '',
    startedAt: entry ? isoToLocalInput(entry.startedAt) : '', endedAt: entry?.endedAt ? isoToLocalInput(entry.endedAt) : '',
  });
  const [form, setForm] = useState(init);
  const [key, setKey] = useState<string | null>(null);
  const k = open ? entry?.id ?? 'new' : null;
  if (k !== key) { setKey(k); setForm(init()); }
  const [deleting, setDeleting] = useState(false);
  const done = () => { qc.invalidateQueries({ queryKey: ['work-time'] }); onClose(); };
  const save = useMutation({
    mutationFn: () => {
      const req = { taskId: form.taskId || null, description: form.description || undefined, startedAt: localInputToIso(form.startedAt), endedAt: localInputToIso(form.endedAt) };
      return entry ? workTimeApi.updateEntry(entry.id, req) : workTimeApi.createEntry(req);
    },
    onSuccess: done,
  });
  const remove = useMutation({ mutationFn: () => workTimeApi.removeEntry(entry!.id), onSuccess: () => { setDeleting(false); done(); } });
  const endBad = form.startedAt !== '' && form.endedAt !== '' && form.endedAt <= form.startedAt;
  return (
    <>
      <Modal open={open} onClose={onClose} title={entry ? 'Edit time entry' : 'Log time'} size="sm"
             footer={<>
               {entry && <Button variant="ghost" className="mr-auto text-danger" onClick={() => setDeleting(true)}>Delete</Button>}
               <Button variant="secondary" onClick={onClose}>Cancel</Button>
               <Button onClick={() => save.mutate()} disabled={!form.startedAt || !form.endedAt || endBad || (!form.taskId && !form.description.trim())} loading={save.isPending}>Save</Button>
             </>}>
        <div className="flex flex-col gap-4">
          <ErrorBanner error={save.error} />
          <Select label="Task" value={form.taskId} onChange={(e) => setForm({ ...form, taskId: e.target.value })}>
            <option value="">No task</option>
            {(openTasks.data ?? []).map((t) => <option key={t.id} value={t.id}>{t.title}</option>)}
            {entry?.task && !(openTasks.data ?? []).some((t) => t.id === entry.task!.id) && <option value={entry.task.id}>{entry.task.title}</option>}
          </Select>
          <Input label="Description" value={form.description} maxLength={200} onChange={(e) => setForm({ ...form, description: e.target.value })} />
          <Input label="Started" type="datetime-local" value={form.startedAt} onChange={(e) => setForm({ ...form, startedAt: e.target.value })} />
          <Input label="Ended" type="datetime-local" value={form.endedAt} onChange={(e) => setForm({ ...form, endedAt: e.target.value })} error={endBad ? 'After the start' : undefined} />
        </div>
      </Modal>
      <ConfirmDialog open={deleting} title="Delete time entry?" message="The logged minutes are removed from your reports." loading={remove.isPending}
                     onCancel={() => setDeleting(false)} onConfirm={() => remove.mutate()} />
    </>
  );
}

export function EntryList({ from, to }: { from: string; to: string }) {
  const entries = useQuery({ queryKey: ['work-time', 'entries', from, to], queryFn: () => workTimeApi.entries(from, to) });
  const [editing, setEditing] = useState<{ e?: TimeEntry } | null>(null);
  const list = entries.data ?? [];
  const total = list.reduce((s, e) => s + e.minutes, 0);
  return (
    <Card className="p-5">
      <CardHeader title="Time log" subtitle={`${hoursText(total)} logged`} action={<Button size="sm" variant="secondary" onClick={() => setEditing({})}>Log time</Button>} />
      <ErrorBanner error={entries.error} />
      {entries.isLoading ? <Spinner /> : list.length === 0 ? <EmptyState title="Nothing logged" description="Start the timer or add time by hand." /> : (
        <ul className="divide-y divide-border">
          {list.map((e) => (
            <li key={e.id} className="flex items-center justify-between gap-3 py-2 text-sm">
              <div className="min-w-0">
                <p className="truncate font-medium">{e.task?.title ?? e.description ?? 'Untitled work'}</p>
                <p className="text-xs text-muted">{formatDate(e.startedAt, { weekday: 'short', day: 'numeric', month: 'short' })} {formatTime(e.startedAt)}{e.endedAt ? ` - ${formatTime(e.endedAt)}` : ' - running'}{e.project ? ` - ${e.project.name}` : ''}{e.source === 'MANUAL' ? ' - manual' : ''}</p>
              </div>
              <span className="flex items-center gap-2">
                <span className="tabular-nums">{hoursText(e.minutes)}</span>
                {!e.running && <Button variant="ghost" size="icon" aria-label={`Edit entry ${e.task?.title ?? e.description ?? ''}`} onClick={() => setEditing({ e })}><Pencil className="h-4 w-4" /></Button>}
              </span>
            </li>
          ))}
        </ul>
      )}
      <EntryModal open={editing !== null} entry={editing?.e} onClose={() => setEditing(null)} />
    </Card>
  );
}
