import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { CalendarClock } from 'lucide-react';
import { Button, Card, CardHeader } from '@/components/ui';
import { formatLKR } from '@/lib/format';
import { cn } from '@/lib/cn';
import { recurringApi, type Bill } from '../api';
import { dueLabel } from '../utils';
import { SettleModal } from '../components/SettleModal';

/** Today dashboard: payments due in the next 7 days (E20-04 builds on this). */
export function UpcomingBillsWidget() {
  const { data } = useQuery({ queryKey: ['bills', 'upcoming', 7], queryFn: () => recurringApi.upcoming(7) });
  const [settling, setSettling] = useState<Bill | null>(null);
  const bills = [...(data?.overdue ?? []), ...(data?.upcoming ?? [])].slice(0, 5);
  return (
    <Card>
      <CardHeader title="Upcoming payments" icon={<CalendarClock className="h-5 w-5" />}
                  action={<Link to="/bills" className="text-sm text-brand">All</Link>} />
      {bills.length === 0 ? (
        <p className="text-sm text-muted">Nothing due in the next 7 days.</p>
      ) : (
        <ul className="flex flex-col gap-3">
          {bills.map((b) => (
            <li key={b.id} className="flex items-center gap-2">
              <div className="min-w-0 flex-1">
                <p className="truncate text-sm font-medium">{b.name}</p>
                <p className={cn('text-xs', b.overdue ? 'text-danger' : 'text-muted')}>{dueLabel(b)}</p>
              </div>
              <span className="text-sm font-semibold">{formatLKR(b.amount, { whole: true })}</span>
              <Button size="sm" variant="secondary" onClick={() => setSettling(b)}>{b.direction === 'INCOME' ? 'Got it' : 'Pay'}</Button>
            </li>
          ))}
        </ul>
      )}
      {data && data.totalToPay > 0 && <p className="mt-3 text-xs text-muted">Keep {formatLKR(data.totalToPay, { whole: true })} ready this week.</p>}
      <SettleModal bill={settling} onClose={() => setSettling(null)} />
    </Card>
  );
}
