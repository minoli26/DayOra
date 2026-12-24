import { useState } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { ChevronDown, ChevronUp, Pencil, Plus, Trash2 } from 'lucide-react';
import { Badge, Button, Card, ProgressBar } from '@/components/ui';
import { formatDate, formatTime } from '@/lib/format';
import { assessmentApi, STATUS_LABEL, STATUS_TONE, type Assignment, type AssignmentStatus } from '../api';
import { CountdownBadge } from './Countdown';
import { textTint } from '@/lib/tint';

const NEXT: Partial<Record<AssignmentStatus, { to: AssignmentStatus; label: string }>> = {
  NOT_STARTED: { to: 'IN_PROGRESS', label: 'Start' },
  IN_PROGRESS: { to: 'SUBMITTED', label: 'Mark submitted' },
};

/** One assignment with status, countdown, weighting and its checklist (E10-02, E10-04, E10-05). */
export function AssignmentCard({ assignment: a, onEdit, onGrade }: { assignment: Assignment; onEdit?: () => void; onGrade?: () => void }) {
  const qc = useQueryClient();
  const [open, setOpen] = useState(false);
  const [step, setStep] = useState('');
  const refresh = () => qc.invalidateQueries({ queryKey: ['assessments'] });
  const status = useMutation({ mutationFn: (to: AssignmentStatus) => assessmentApi.setStatus(a.id, to), onSuccess: refresh });
  const add = useMutation({ mutationFn: () => assessmentApi.addSubtask(a.id, step.trim()), onSuccess: () => { setStep(''); refresh(); } });
  const toggle = useMutation({ mutationFn: (s: { id: string; title: string; done: boolean }) => assessmentApi.updateSubtask(s.id, { title: s.title, done: s.done }), onSuccess: refresh });
  const remove = useMutation({ mutationFn: (id: string) => assessmentApi.removeSubtask(id), onSuccess: refresh });
  const next = NEXT[a.status];
  const isOpen = a.status === 'NOT_STARTED' || a.status === 'IN_PROGRESS';

  return (
    <Card className="border-l-4" style={{ borderLeftColor: a.module?.color ?? '#64748b' }}>
      <div className="flex flex-wrap items-start gap-2">
        <div className="min-w-0 flex-1 basis-full sm:basis-0">
          <p className="text-xs font-semibold" style={textTint(a.module?.color)}>{a.module?.code}</p>
          <h3 className="font-semibold leading-snug">{a.title}</h3>
          <p className="mt-1 text-xs text-muted">Due {formatDate(a.dueAt, { weekday: 'short', day: 'numeric', month: 'short' })} {formatTime(a.dueAt)} - {a.weight}% of module{a.effortHours ? ` - ~${a.effortHours} h` : ''} - difficulty {a.difficulty}/5</p>
        </div>
        <Badge tone={STATUS_TONE[a.status]}>{STATUS_LABEL[a.status]}</Badge>
        {isOpen && <CountdownBadge dueAt={a.dueAt} />}
      </div>
      {a.status === 'GRADED' && (
        <p className="mt-3 rounded-xl bg-success/10 p-3 text-sm"><strong>{a.marks} / {a.maxMarks}</strong> ({a.percent}%){a.feedback && <span className="text-muted"> - {a.feedback}</span>}</p>
      )}
      <div className="mt-3">
        <ProgressBar value={a.progress} label={`${a.title} progress`} tone={a.progress === 100 ? 'success' : 'brand'} />
        <button type="button" className="mt-1 flex items-center gap-1 text-xs text-muted hover:text-fg" onClick={() => setOpen(!open)} aria-expanded={open}>
          {open ? <ChevronUp className="h-3 w-3" /> : <ChevronDown className="h-3 w-3" />}
          Checklist {a.subtasksDone}/{a.subtasksTotal} ({a.progress}%)
        </button>
      </div>
      {open && (
        <div className="mt-2 flex flex-col gap-1">
          {a.subtasks.map((s) => (
            <div key={s.id} className="flex items-center gap-2 text-sm">
              <input type="checkbox" className="h-4 w-4 accent-[rgb(var(--brand))]" checked={s.done} aria-label={s.title}
                     onChange={(e) => toggle.mutate({ id: s.id, title: s.title, done: e.target.checked })} />
              <span className={s.done ? 'text-muted line-through' : ''}>{s.title}</span>
              <button type="button" className="ml-auto rounded p-1" aria-label={`Remove ${s.title}`} onClick={() => remove.mutate(s.id)}>
                <Trash2 className="h-3.5 w-3.5 text-muted" />
              </button>
            </div>
          ))}
          <form className="mt-1 flex gap-2" onSubmit={(e) => { e.preventDefault(); if (step.trim()) add.mutate(); }}>
            <input className="input h-8 flex-1 text-sm" placeholder="Add a step" value={step} maxLength={200} onChange={(e) => setStep(e.target.value)} aria-label="New step" />
            <Button size="sm" type="submit" variant="secondary" icon={<Plus className="h-3.5 w-3.5" />} disabled={!step.trim()}>Add</Button>
          </form>
        </div>
      )}
      <div className="mt-3 flex flex-wrap gap-2">
        {next && <Button size="sm" onClick={() => status.mutate(next.to)} loading={status.isPending}>{next.label}</Button>}
        {a.status === 'SUBMITTED' && onGrade && <Button size="sm" onClick={onGrade}>Enter grade</Button>}
        {a.status === 'GRADED' && onGrade && <Button size="sm" variant="secondary" onClick={onGrade}>Edit grade</Button>}
        {(a.status === 'SUBMITTED' || a.status === 'GRADED') && <Button size="sm" variant="ghost" onClick={() => status.mutate('IN_PROGRESS')}>Reopen</Button>}
        {onEdit && <Button size="sm" variant="ghost" icon={<Pencil className="h-3.5 w-3.5" />} onClick={onEdit}>Edit</Button>}
      </div>
    </Card>
  );
}
