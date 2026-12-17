import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { AlarmClock } from 'lucide-react';
import { Badge, Card, CardHeader } from '@/components/ui';
import { formatDate } from '@/lib/format';
import { assessmentApi, assessmentKeys, countdown, URGENCY_TONE } from '../api';
import { useNow } from '../components/useNow';

/** Upcoming deadlines and exams with live countdowns on the Today page (E10-04). */
export function DeadlinesWidget() {
  const { data = [] } = useQuery({ queryKey: assessmentKeys.deadlines, queryFn: () => assessmentApi.deadlines(14) });
  const now = useNow();
  return (
    <Card>
      <CardHeader title="Upcoming deadlines" subtitle="Next 14 days" icon={<AlarmClock className="h-5 w-5" />} action={<Link to="/assignments" className="text-sm text-brand">All</Link>} />
      {data.length === 0 ? <p className="text-sm text-muted">Nothing due in the next two weeks.</p> : (
        <ul className="flex flex-col gap-3">
          {data.slice(0, 5).map((d) => {
            const c = countdown(d.dueAt, now);
            return (
              <li key={`${d.kind}-${d.id}`} className="flex items-center gap-3 text-sm">
                <span className="h-8 w-1 shrink-0 rounded-full" style={{ backgroundColor: d.module?.color ?? '#64748b' }} aria-hidden />
                <div className="min-w-0 flex-1">
                  <p className="truncate font-medium">{d.kind === 'EXAM' ? 'Exam: ' : ''}{d.title}</p>
                  <p className="text-xs text-muted">{d.module?.code} - {formatDate(d.dueAt, { weekday: 'short', day: 'numeric', month: 'short' })}{d.kind === 'ASSIGNMENT' ? ` - ${d.progress}% done` : ''}</p>
                </div>
                <Badge tone={URGENCY_TONE[c.urgency]}>{c.text}</Badge>
              </li>
            );
          })}
        </ul>
      )}
    </Card>
  );
}
