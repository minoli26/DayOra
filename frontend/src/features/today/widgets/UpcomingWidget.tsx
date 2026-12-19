import { Link } from 'react-router-dom';
import { CalendarRange } from 'lucide-react';
import { Badge, Card, CardHeader } from '@/components/ui';
import { cn } from '@/lib/cn';
import { dayLabel, formatLKR } from '@/lib/format';
import type { SourceType } from '@/features/calendar/api';
import type { UpcomingItem } from '../api';
import { useToday } from '../hooks';

const KIND: Partial<Record<SourceType, string>> = {
  BILL: 'Payment', ASSIGNMENT: 'Assignment', EXAM: 'Exam', WORK_TASK: 'Work', PERSONAL_TASK: 'To-do',
};
const SHOWN = 8;

/** Payments and deadlines of the next 7 days in one list, grouped by day (E20-04). */
export function UpcomingWidget() {
  const { data } = useToday();
  const items = data?.upcoming.items ?? [];
  const groups = new Map<string, UpcomingItem[]>();
  for (const i of items.slice(0, SHOWN)) {
    const key = i.overdue ? 'Overdue' : dayLabel(i.date);
    groups.set(key, [...(groups.get(key) ?? []), i]);
  }
  return (
    <Card>
      <CardHeader title="Next 7 days" icon={<CalendarRange className="h-5 w-5" />}
                  action={<Link to="/calendar" className="text-sm text-brand">Calendar</Link>} />
      {data && items.length === 0 && <p className="text-sm text-muted">No payments or deadlines in the next 7 days.</p>}
      <div className="flex flex-col gap-3">
        {[...groups].map(([day, list]) => (
          <section key={day} aria-label={day}>
            <h3 className={cn('mb-1 text-xs font-semibold uppercase tracking-wide', day === 'Overdue' ? 'text-danger' : 'text-muted')}>{day}</h3>
            <ul className="flex flex-col gap-1.5">
              {list.map((i) => (
                <li key={i.item.id} className="flex items-center gap-2 text-sm">
                  <Link to={i.item.link} className="min-w-0 flex-1 truncate font-medium hover:underline">{i.item.title}</Link>
                  {i.item.cost !== null && <span className="font-semibold">{formatLKR(i.item.cost, { whole: true })}</span>}
                  <Badge tone={i.item.type === 'BILL' ? 'warning' : 'neutral'}>{KIND[i.item.type] ?? 'Task'}</Badge>
                </li>
              ))}
            </ul>
          </section>
        ))}
      </div>
      {items.length > SHOWN && <p className="mt-2 text-xs text-muted">and {items.length - SHOWN} more</p>}
      {!!data && data.upcoming.totalToPay > 0 && <p className="mt-3 text-xs text-muted">Keep {formatLKR(data.upcoming.totalToPay, { whole: true })} ready for payments.</p>}
    </Card>
  );
}
