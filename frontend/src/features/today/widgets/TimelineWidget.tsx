import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Check, Clock3, Play, Square } from 'lucide-react';
import { Badge, Button, Card, CardHeader, ErrorBanner, Spinner } from '@/components/ui';
import { cn } from '@/lib/cn';
import { formatTime } from '@/lib/format';
import { CATEGORY_COLORS } from '@/features/calendar/utils';
import { workTimeApi } from '@/features/work-time/api';
import type { TimelineItem } from '../api';
import { useComplete, useNow, useToday } from '../hooks';
import { progressOf, timeLeft, timelineStates, type ItemState } from '../utils';

/** Today in time order: the running item is highlighted, tasks can be ticked off or timed right here (E20-01). */
export function TimelineWidget() {
  const { data, error, isLoading } = useToday();
  const now = useNow();
  const complete = useComplete();
  const [undo, setUndo] = useState<{ itemId: string; title: string } | null>(null);
  const items = data?.timeline ?? [];
  const states = timelineStates(items, now);
  const allDay = items.filter((t) => t.item.allDay);
  const timed = items.filter((t) => !t.item.allDay);

  const toggle = (t: TimelineItem) =>
    complete.mutate({ itemId: t.item.id, done: !t.done, title: t.item.title }, {
      onSuccess: () => setUndo(!t.done && t.item.sourceType !== 'STUDY_SESSION' ? { itemId: t.item.id, title: t.item.title } : null),
    });

  return (
    <Card>
      <CardHeader title="Today's timeline" icon={<Clock3 className="h-5 w-5" />}
                  action={<Link to="/calendar" className="text-sm text-brand">Calendar</Link>} />
      <ErrorBanner error={error ?? complete.error} />
      {undo && (
        <p role="status" className="mb-3 flex items-center justify-between gap-2 rounded-xl bg-success/10 px-3 py-2 text-sm">
          <span className="min-w-0 truncate">&quot;{undo.title}&quot; is done.</span>
          <Button size="sm" variant="ghost" loading={complete.isPending}
                  onClick={() => complete.mutate({ itemId: undo.itemId, done: false, title: undo.title }, { onSuccess: () => setUndo(null) })}>
            Undo
          </Button>
        </p>
      )}
      {isLoading ? <Spinner /> : items.length === 0 && !error ? (
        <p className="text-sm text-muted">Nothing planned today. <Link to="/calendar" className="text-brand">Add something to your calendar</Link>.</p>
      ) : (
        <>
          {allDay.length > 0 && (
            <ul className="mb-3 flex flex-wrap gap-2" aria-label="All day">
              {allDay.map((t) => (
                <li key={t.item.id} className={cn('flex items-center gap-2 rounded-full border border-border px-3 py-1 text-sm', t.done && 'text-muted line-through')}>
                  <Dot t={t} />{t.item.title}
                  {t.completable && <DoneButton t={t} small pending={complete.isPending} onClick={() => toggle(t)} />}
                </li>
              ))}
            </ul>
          )}
          <ol className="flex flex-col gap-1" aria-label="Timeline">
            {timed.map((t) => (
              <Row key={t.item.id} t={t} now={now} state={states.get(t.item.id) ?? 'later'} pending={complete.isPending} onToggle={() => toggle(t)} />
            ))}
          </ol>
        </>
      )}
    </Card>
  );
}

function Dot({ t }: { t: TimelineItem }) {
  return <span className="h-2.5 w-2.5 shrink-0 rounded-full" style={{ backgroundColor: t.item.color ?? CATEGORY_COLORS[t.item.category] }} aria-hidden />;
}

function Row({ t, now, state, pending, onToggle }: { t: TimelineItem; now: number; state: ItemState; pending: boolean; onToggle: () => void }) {
  const point = t.item.start === t.item.end;
  return (
    <li aria-current={state === 'current' ? 'time' : undefined}
        className={cn('flex items-center gap-3 rounded-xl px-3 py-2', state === 'current' && 'bg-brand/10 ring-1 ring-brand/30',
          (state === 'past' || state === 'done') && 'text-muted')}>
      <span className="w-12 shrink-0 text-sm font-semibold tabular-nums">{formatTime(t.item.start)}</span>
      <Dot t={t} />
      <div className="min-w-0 flex-1">
        <p className={cn('truncate text-sm font-medium', t.done && 'line-through')}>{t.item.title}</p>
        <p className="truncate text-xs text-muted">
          {state === 'current' ? timeLeft(t.item.end, now) : point ? 'Deadline' : `until ${formatTime(t.item.end)}`}
          {t.item.location ? ` · ${t.item.location}` : ''}
        </p>
        {state === 'current' && (
          <div className="mt-1 h-1 overflow-hidden rounded-full bg-brand/15" aria-hidden>
            <div className="h-full bg-brand" style={{ width: `${progressOf(t.item.start, t.item.end, now)}%` }} />
          </div>
        )}
      </div>
      {state === 'current' && <Badge tone="brand">Now</Badge>}
      {state === 'next' && <Badge>Next</Badge>}
      {t.timer && !t.done && <TimerButton t={t} />}
      {t.completable && <DoneButton t={t} pending={pending} onClick={onToggle} />}
    </li>
  );
}

function DoneButton({ t, small, pending, onClick }: { t: TimelineItem; small?: boolean; pending: boolean; onClick: () => void }) {
  return (
    <button type="button" onClick={onClick} disabled={pending} aria-pressed={t.done}
            aria-label={t.done ? `Mark "${t.item.title}" as not done` : `Mark "${t.item.title}" as done`}
            className={cn('flex shrink-0 items-center justify-center rounded-full border transition-colors', small ? 'h-6 w-6' : 'h-8 w-8',
              t.done ? 'border-success bg-success text-white dark:text-slate-950' : 'border-border text-muted hover:border-success hover:text-success')}>
      <Check className="h-4 w-4" aria-hidden />
    </button>
  );
}

/** Starts the work timer for a task or meeting, or stops it when it is already running for this item. */
function TimerButton({ t }: { t: TimelineItem }) {
  const qc = useQueryClient();
  const { data: running } = useQuery({ queryKey: ['work-time', 'running'], queryFn: workTimeApi.running });
  const isTask = t.item.sourceType === 'WORK_TASK';
  const mine = !!running && (isTask ? running.task?.id === t.item.sourceId : !running.task && running.description === t.item.title);
  const change = useMutation({
    mutationFn: () => mine ? workTimeApi.stop() : workTimeApi.start(isTask ? { taskId: t.item.sourceId } : { description: t.item.title }),
    onSettled: () => qc.invalidateQueries({ queryKey: ['work-time'] }),
  });
  const blocked = !!running && !mine;
  return (
    <button type="button" disabled={change.isPending || blocked} onClick={() => change.mutate()}
            title={blocked ? 'Another timer is running' : undefined}
            aria-label={mine ? `Stop timer for "${t.item.title}"` : `Start timer for "${t.item.title}"`}
            className={cn('flex h-8 w-8 shrink-0 items-center justify-center rounded-full border transition-colors disabled:opacity-40',
              mine ? 'border-danger text-danger' : 'border-border text-muted hover:border-brand hover:text-brand')}>
      {mine ? <Square className="h-3.5 w-3.5" aria-hidden /> : <Play className="h-3.5 w-3.5" aria-hidden />}
    </button>
  );
}
