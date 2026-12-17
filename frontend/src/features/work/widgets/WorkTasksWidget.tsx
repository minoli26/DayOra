import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { Briefcase } from 'lucide-react';
import { Badge, Card, CardHeader } from '@/components/ui';
import { PRIORITY_LABEL, PRIORITY_TONE, workApi } from '../api';
import { DueText } from '../components/TaskCard';

/** Open work tasks due in the next 7 days, overdue first (E15). */
export function WorkTasksWidget() {
  const { data } = useQuery({ queryKey: ['work', 'tasks', { widget: true }], queryFn: () => workApi.tasks({ due: 'week', sort: 'due' }) });
  const open = (data ?? []).filter((t) => t.status !== 'DONE').slice(0, 5);
  return (
    <Card>
      <CardHeader title="Work this week" icon={<Briefcase className="h-5 w-5" />} action={<Link to="/tasks" className="text-sm text-brand">All tasks</Link>} />
      {open.length === 0 ? <p className="text-sm text-muted">No work tasks due in the next 7 days.</p> : (
        <ul className="flex flex-col gap-2">
          {open.map((t) => (
            <li key={t.id} className="flex items-center justify-between gap-2">
              <div className="min-w-0"><p className="truncate text-sm font-medium">{t.title}</p><DueText task={t} /></div>
              <Badge tone={PRIORITY_TONE[t.priority]}>{PRIORITY_LABEL[t.priority]}</Badge>
            </li>
          ))}
        </ul>
      )}
    </Card>
  );
}
