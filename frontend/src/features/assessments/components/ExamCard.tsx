import { useState } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { MapPin, Pencil, Plus, X } from 'lucide-react';
import { Badge, Button, Card, ErrorBanner, Input, ProgressBar } from '@/components/ui';
import { formatDate, formatTime } from '@/lib/format';
import { assessmentApi, EXAM_TYPE_LABEL, type Exam } from '../api';
import { CountdownBadge } from './Countdown';
import { textTint } from '@/lib/tint';

/** An exam with countdown, revision topics and the result once known (E10-03, E10-04). */
export function ExamCard({ exam: e, onEdit }: { exam: Exam; onEdit?: () => void }) {
  const qc = useQueryClient();
  const refresh = () => qc.invalidateQueries({ queryKey: ['assessments'] });
  const [topic, setTopic] = useState('');
  const [marks, setMarks] = useState('');
  const add = useMutation({ mutationFn: () => assessmentApi.addTopic(e.id, topic.trim()), onSuccess: () => { setTopic(''); refresh(); } });
  const toggle = useMutation({ mutationFn: (t: { id: string; title: string; covered: boolean }) => assessmentApi.updateTopic(t.id, { title: t.title, covered: t.covered }), onSuccess: refresh });
  const removeTopic = useMutation({ mutationFn: assessmentApi.removeTopic, onSuccess: refresh });
  const result = useMutation({ mutationFn: () => assessmentApi.result(e.id, { marks: Number(marks) }), onSuccess: () => { setMarks(''); refresh(); } });
  const upcoming = new Date(e.startsAt).getTime() > Date.now();

  return (
    <Card className="border-l-4" style={{ borderLeftColor: e.module?.color ?? '#64748b' }}>
      <div className="flex flex-wrap items-start gap-2">
        <div className="min-w-0 flex-1">
          <p className="text-xs font-semibold" style={textTint(e.module?.color)}>{e.module?.code} - {EXAM_TYPE_LABEL[e.examType]}</p>
          <h3 className="font-semibold">{e.title}</h3>
          <p className="mt-1 flex flex-wrap items-center gap-1 text-xs text-muted">
            {formatDate(e.startsAt, { weekday: 'short', day: 'numeric', month: 'short' })} {formatTime(e.startsAt)} - {e.durationMinutes} min - {e.weight}% of module
            {e.venue && <><MapPin className="ml-1 h-3 w-3" />{e.venue}</>}
          </p>
        </div>
        {upcoming && <CountdownBadge dueAt={e.startsAt} />}
        {e.percent != null && <Badge tone="success">{e.marks} / {e.maxMarks} ({e.percent}%)</Badge>}
      </div>
      {e.topicsTotal > 0 && (
        <div className="mt-3">
          <ProgressBar value={e.readiness} label={`${e.title} readiness`} tone={e.readiness === 100 ? 'success' : 'brand'} />
          <p className="mt-1 text-xs text-muted">Topics revised {e.topicsCovered}/{e.topicsTotal}</p>
        </div>
      )}
      <ErrorBanner error={add.error ?? toggle.error ?? removeTopic.error ?? result.error} />
      <ul className="mt-2 flex flex-col gap-1">
        {e.topics.map((t) => (
          <li key={t.id} className="flex items-center gap-2 text-sm">
            <input type="checkbox" className="h-4 w-4 accent-[rgb(var(--brand))]" checked={t.covered} aria-label={t.title}
                   onChange={(ev) => toggle.mutate({ id: t.id, title: t.title, covered: ev.target.checked })} />
            <span className={t.covered ? 'text-muted line-through' : ''}>{t.title}</span>
            <button type="button" className="ml-auto rounded p-1 text-muted hover:text-danger" aria-label={`Remove topic ${t.title}`}
                    disabled={removeTopic.isPending} onClick={() => removeTopic.mutate(t.id)}>
              <X className="h-3.5 w-3.5" />
            </button>
          </li>
        ))}
      </ul>
      {upcoming ? (
        <form className="mt-2 flex gap-2" onSubmit={(ev) => { ev.preventDefault(); if (topic.trim()) add.mutate(); }}>
          <input className="input h-8 flex-1 text-sm" placeholder="Add a topic to revise" value={topic} maxLength={200} onChange={(ev) => setTopic(ev.target.value)} aria-label="New topic" />
          <Button size="sm" variant="secondary" type="submit" icon={<Plus className="h-3.5 w-3.5" />} disabled={!topic.trim()}>Add</Button>
        </form>
      ) : e.marks == null && (
        <form className="mt-3 flex items-end gap-2" onSubmit={(ev) => { ev.preventDefault(); result.mutate(); }}>
          <Input label={`Result (out of ${e.maxMarks})`} type="number" min="0" max={e.maxMarks} value={marks} onChange={(ev) => setMarks(ev.target.value)} />
          <Button type="submit" size="sm" disabled={marks === '' || Number(marks) > e.maxMarks} loading={result.isPending}>Save result</Button>
        </form>
      )}
      {onEdit && <Button size="sm" variant="ghost" className="mt-2" icon={<Pencil className="h-3.5 w-3.5" />} onClick={onEdit}>Edit</Button>}
    </Card>
  );
}
