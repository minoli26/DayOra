import { useState } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { CalendarClock, CheckSquare, Plus, Square } from 'lucide-react';
import { Badge, Button } from '@/components/ui';
import { cn } from '@/lib/cn';
import { formatDate, formatTime } from '@/lib/format';
import { PRIORITY_LABEL, PRIORITY_TONE, STATUS_LABEL, minutesText, workApi, type Task } from '../api';

export function DueText({ task }: { task: Task }) {
  if (!task.dueAt) return null;
  return (
    <span className={cn('inline-flex items-center gap-1 text-xs', task.overdue ? 'font-medium text-danger' : 'text-muted')}>
      <CalendarClock className="h-3.5 w-3.5" aria-hidden />
      {task.overdue ? 'Overdue - ' : ''}{formatDate(task.dueAt)} {formatTime(task.dueAt)}
    </span>
  );
}

/** Compact card used on the board and in the matrix. */
export function TaskCard({ task, onOpen }: { task: Task; onOpen: (t: Task) => void }) {
  return (
    <div className="rounded-xl border border-border bg-surface p-3 shadow-sm">
      <button type="button" className="w-full text-left text-sm font-medium hover:text-brand" onClick={() => onOpen(task)}>{task.title}</button>
      <div className="mt-2 flex flex-wrap items-center gap-1.5">
        <Badge tone={PRIORITY_TONE[task.priority]}>{PRIORITY_LABEL[task.priority]}</Badge>
        {task.project && <span className="inline-flex items-center gap-1 text-xs text-muted"><span className="h-2 w-2 rounded-full" style={{ background: task.project.color }} />{task.project.name}</span>}
        {task.subtasksTotal > 0 && <span className="text-xs text-muted">{task.subtasksDone}/{task.subtasksTotal}</span>}
      </div>
      <div className="mt-1"><DueText task={task} /></div>
    </div>
  );
}

/** A full row for the list view with tick-off and inline subtasks (E15-01, E15-04). */
export function TaskRow({ task, onOpen }: { task: Task; onOpen: (t: Task) => void }) {
  const qc = useQueryClient();
  const [open, setOpen] = useState(false);
  const [newSub, setNewSub] = useState('');
  const toggle = useMutation({ mutationFn: (t: Task) => workApi.setDone(t.id, t.status !== 'DONE'), onSuccess: () => qc.invalidateQueries({ queryKey: ['work'] }) });
  const add = useMutation({ mutationFn: () => workApi.addSubtask(task.id, newSub.trim()), onSuccess: () => { setNewSub(''); qc.invalidateQueries({ queryKey: ['work'] }); } });
  const done = task.status === 'DONE';
  return (
    <li className="rounded-xl border border-border bg-surface p-3">
      <div className="flex items-start gap-3">
        <button type="button" aria-label={done ? `Mark ${task.title} not done` : `Mark ${task.title} done`} onClick={() => toggle.mutate(task)} className="mt-0.5 text-muted hover:text-brand">
          {done ? <CheckSquare className="h-5 w-5 text-success" /> : <Square className="h-5 w-5" />}
        </button>
        <div className="min-w-0 flex-1">
          <button type="button" className={cn('text-left font-medium hover:text-brand', done && 'text-muted line-through')} onClick={() => onOpen(task)}>{task.title}</button>
          <div className="mt-1 flex flex-wrap items-center gap-2">
            <Badge tone={PRIORITY_TONE[task.priority]}>{PRIORITY_LABEL[task.priority]}</Badge>
            <Badge>{STATUS_LABEL[task.status]}</Badge>
            {task.project && <span className="inline-flex items-center gap-1 text-xs text-muted"><span className="h-2 w-2 rounded-full" style={{ background: task.project.color }} />{task.project.name}</span>}
            <DueText task={task} />
            {task.estimateMinutes != null && <span className="text-xs text-muted">Est. {minutesText(task.estimateMinutes)}</span>}
            {task.tags.map((t) => <span key={t} className="text-xs text-brand">#{t}</span>)}
          </div>
        </div>
        <Button variant="ghost" size="sm" onClick={() => setOpen(!open)} aria-expanded={open}>
          Subtasks {task.subtasksTotal > 0 ? `${task.subtasksDone}/${task.subtasksTotal}` : ''}
        </Button>
      </div>
      {open && (
        <div className="ml-8 mt-3 flex flex-col gap-2">
          {task.subtasks.map((s) => (
            <label key={s.id} className="flex items-center gap-2 text-sm">
              <input type="checkbox" checked={s.status === 'DONE'} onChange={() => toggle.mutate(s)} />
              <span className={cn(s.status === 'DONE' && 'text-muted line-through')}>{s.title}</span>
            </label>
          ))}
          <form className="flex gap-2" onSubmit={(e) => { e.preventDefault(); if (newSub.trim()) add.mutate(); }}>
            <input aria-label="New subtask" className="flex-1 rounded-lg border border-border bg-surface px-2 py-1 text-sm" value={newSub} maxLength={150}
                   onChange={(e) => setNewSub(e.target.value)} placeholder="Add a subtask" />
            <Button size="sm" variant="secondary" type="submit" icon={<Plus className="h-4 w-4" />} disabled={!newSub.trim()} loading={add.isPending}>Add</Button>
          </form>
        </div>
      )}
    </li>
  );
}
