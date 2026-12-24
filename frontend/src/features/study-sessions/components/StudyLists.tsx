import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { CalendarPlus, Play, Plus, Star, Timer } from 'lucide-react';
import { useNavigate } from 'react-router-dom';
import { Badge, Button, Card, EmptyState, ErrorBanner, Spinner } from '@/components/ui';
import { formatDate, formatTime, isoDate } from '@/lib/format';
import { minutesLabel, studySessionApi, type StudyLog, type StudySession } from '../api';
import { usePomodoro } from '../pomodoro';
import { LogModal } from './LogModal';
import { SessionModal } from './SessionModal';
import { textTint } from '@/lib/tint';

const STATUS_TONE = { PLANNED: 'brand', DONE: 'success', SKIPPED: 'neutral' } as const;

/** Planned sessions for the next two weeks (E11-01). */
export function SessionPlan({ onStartTimer }: { onStartTimer?: () => void }) {
  const qc = useQueryClient();
  const from = isoDate(new Date(Date.now() - 86400_000));
  const to = isoDate(new Date(Date.now() + 14 * 86400_000));
  const { data = [], isLoading, error } = useQuery({ queryKey: ['study-sessions', 'plan', from, to], queryFn: () => studySessionApi.sessions(from, to) });
  const [editing, setEditing] = useState<{ s?: StudySession } | null>(null);
  const skip = useMutation({ mutationFn: studySessionApi.skip, onSuccess: () => qc.invalidateQueries({ queryKey: ['study-sessions'] }) });
  const setTarget = usePomodoro((s) => s.setTarget);
  const navigate = useNavigate();
  return (
    <div>
      <div className="mb-4 flex justify-end"><Button icon={<CalendarPlus className="h-4 w-4" />} onClick={() => setEditing({})}>Plan session</Button></div>
      <ErrorBanner error={error ?? skip.error} />
      {isLoading ? <Spinner /> : data.length === 0 ? (
        <EmptyState icon={<CalendarPlus className="h-8 w-8" />} title="No study sessions planned" description="Plan focused blocks for each module around your lectures." />
      ) : (
        <ul className="flex flex-col gap-3">
          {data.map((s) => (
            <li key={s.id}>
              <Card className="flex flex-wrap items-center gap-3 border-l-4 p-4" style={{ borderLeftColor: s.module?.color }}>
                <div className="min-w-0 flex-1 basis-full sm:basis-0">
                  <p className="font-medium">{s.title} <span className="text-xs" style={textTint(s.module?.color)}>{s.module?.code}</span></p>
                  <p className="text-xs text-muted">{formatDate(s.plannedStart, { weekday: 'short', day: 'numeric', month: 'short' })} {formatTime(s.plannedStart)} - {formatTime(s.plannedEnd)} ({minutesLabel(s.plannedMinutes)}){s.loggedMinutes > 0 && ` - studied ${minutesLabel(s.loggedMinutes)}`}</p>
                </div>
                <Badge tone={STATUS_TONE[s.status]}>{s.status === 'PLANNED' ? 'Planned' : s.status === 'DONE' ? 'Done' : 'Skipped'}</Badge>
                {s.status === 'PLANNED' && (
                  <>
                    <Button size="sm" icon={<Play className="h-3.5 w-3.5" />} onClick={() => { setTarget(s.module?.id ?? '', s.id); if (onStartTimer) onStartTimer(); else navigate('/study-sessions'); }}>Start timer</Button>
                    <Button size="sm" variant="ghost" onClick={() => skip.mutate(s.id)}>Skip</Button>
                  </>
                )}
                <Button size="sm" variant="ghost" onClick={() => setEditing({ s })}>Edit</Button>
              </Card>
            </li>
          ))}
        </ul>
      )}
      <SessionModal open={Boolean(editing)} session={editing?.s} onClose={() => setEditing(null)} />
    </div>
  );
}

/** Study history with edit and delete (E11-03). Pass moduleId on the module page. */
export function LogList({ moduleId }: { moduleId?: string }) {
  const { data = [], isLoading, error } = useQuery({ queryKey: ['study-sessions', 'logs', moduleId ?? 'all'], queryFn: () => studySessionApi.logs({ moduleId }) });
  const [editing, setEditing] = useState<{ log?: StudyLog } | null>(null);
  const total = data.reduce((s, l) => s + l.durationMinutes, 0);
  return (
    <div>
      <div className="mb-4 flex items-center justify-between gap-2">
        <p className="text-sm text-muted">{data.length} sessions - {minutesLabel(total)}</p>
        <Button icon={<Plus className="h-4 w-4" />} onClick={() => setEditing({})}>Log time</Button>
      </div>
      <ErrorBanner error={error} />
      {isLoading ? <Spinner /> : data.length === 0 ? (
        <EmptyState icon={<Timer className="h-8 w-8" />} title="No study logged yet" description="Use the Pomodoro timer or log time by hand." />
      ) : (
        <Card className="p-0">
          <ul className="divide-y divide-border">
            {data.map((l) => (
              <li key={l.id}>
                <button type="button" className="flex w-full flex-wrap items-center gap-3 px-4 py-3 text-left text-sm hover:bg-surface-2" onClick={() => setEditing({ log: l })}>
                  <span className="h-8 w-1 rounded-full" style={{ backgroundColor: l.module?.color }} aria-hidden />
                  <span className="min-w-0 flex-1">
                    <span className="font-medium">{l.module?.code}</span> <span className="text-muted">{formatDate(l.startedAt, { weekday: 'short', day: 'numeric', month: 'short' })} {formatTime(l.startedAt)}</span>
                    {l.notes && <span className="block truncate text-xs text-muted">{l.notes}</span>}
                  </span>
                  {l.focusRating && <span className="flex items-center gap-0.5 text-xs text-warning"><Star className="h-3 w-3 fill-warning" />{l.focusRating}</span>}
                  <Badge tone={l.source === 'TIMER' ? 'brand' : 'neutral'}>{l.source === 'TIMER' ? `Timer${l.pomodoros ? ` x${l.pomodoros}` : ''}` : 'Manual'}</Badge>
                  <span className="w-20 text-right font-semibold">{minutesLabel(l.durationMinutes)}</span>
                </button>
              </li>
            ))}
          </ul>
        </Card>
      )}
      <LogModal open={Boolean(editing)} log={editing?.log} draft={{ moduleId }} onClose={() => setEditing(null)} />
    </div>
  );
}

/** Module page tab (slot 'study.module.tabs'). */
export function ModuleStudyTab({ moduleId }: { moduleId: string }) {
  return <LogList moduleId={moduleId} />;
}
