import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ListOrdered, PiggyBank } from 'lucide-react';
import { Button, Card, CardHeader, EmptyState, ErrorBanner, Spinner } from '@/components/ui';
import { cn } from '@/lib/cn';
import { formatDate, formatLKR } from '@/lib/format';
import { TYPE_LABELS as ITEM_LABELS } from '@/features/calendar/utils';
import { insightApi } from '../api';

/** Tasks, deadlines and bills in one ranked list, with the reason for each place (E21-10). */
export function PriorityHelper() {
  const { data, error, isLoading } = useQuery({ queryKey: ['insights', 'priorities'], queryFn: insightApi.priorities, staleTime: 0 });
  if (isLoading) return <Spinner />;
  return (
    <div className="flex flex-col gap-5">
      <ErrorBanner error={error} />
      {data?.length === 0 ? (
        <EmptyState icon={<ListOrdered className="h-8 w-8" />} title="Nothing is waiting for you" description="Tasks, deadlines and bills of the next 14 days appear here in the order to handle them." />
      ) : (
        <Card>
          <CardHeader title="What to handle first" subtitle="Ranked by urgency (50%), importance (35%) and cost (15%)" icon={<ListOrdered className="h-5 w-5" />} />
          <ol className="flex flex-col divide-y divide-border">
            {data?.map((r) => (
              <li key={r.item.id} className="flex items-center gap-3 py-3">
                <span className="w-7 shrink-0 text-center text-lg font-bold text-brand">{r.rank}</span>
                <div className="min-w-0 flex-1">
                  <Link to={r.item.link} className="block truncate text-sm font-semibold hover:underline">{r.item.title}</Link>
                  <p className={cn('text-xs', r.overdue ? 'text-danger' : 'text-muted')}>{r.reason}</p>
                </div>
                <span className="hidden text-xs text-muted sm:block">{ITEM_LABELS[r.item.type]}</span>
                <span className="w-10 shrink-0 text-right text-sm font-semibold" title="Score out of 100" aria-label={`Score ${r.score} of 100`}>{r.score}</span>
              </li>
            ))}
          </ol>
        </Card>
      )}
      <Reservations />
    </div>
  );
}

/** Money set aside with "Reserve now". */
function Reservations() {
  const qc = useQueryClient();
  const { data } = useQuery({ queryKey: ['insights', 'reservations'], queryFn: insightApi.reservations });
  const release = useMutation({
    mutationFn: insightApi.release,
    onSuccess: () => Promise.all(['insights', 'safe-to-spend', 'today'].map((k) => qc.invalidateQueries({ queryKey: [k] }))),
  });
  if (!data?.length) return null;
  return (
    <Card>
      <CardHeader title="Reserved money" subtitle="Set aside until the bill is paid" icon={<PiggyBank className="h-5 w-5" />} />
      <ErrorBanner error={release.error} />
      <ul className="flex flex-col gap-3">
        {data.map((r) => (
          <li key={r.billId} className="flex items-center gap-3 text-sm">
            <div className="min-w-0 flex-1"><p className="truncate font-medium">{r.name}</p><p className="text-xs text-muted">Due {formatDate(r.dueDate)}</p></div>
            <span className="font-semibold">{formatLKR(r.reserved, { whole: true })}<span className="font-normal text-muted"> of {formatLKR(r.billAmount, { whole: true })}</span></span>
            <Button size="sm" variant="ghost" loading={release.isPending} onClick={() => release.mutate(r.billId)} aria-label={`Release the money for ${r.name}`}>Release</Button>
          </li>
        ))}
      </ul>
    </Card>
  );
}
