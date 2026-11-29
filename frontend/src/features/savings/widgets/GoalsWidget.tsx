import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { Target } from 'lucide-react';
import { Badge, Card, CardHeader, ProgressBar } from '@/components/ui';
import { formatLKR, formatPercent } from '@/lib/format';
import { goalsApi, STATUS_LABEL, STATUS_TONE } from '../api';

export function GoalsWidget() {
  const { data: goals = [] } = useQuery({ queryKey: ['goals'], queryFn: goalsApi.list });
  const open = goals.filter((g) => g.status !== 'ACHIEVED').slice(0, 3);
  return (
    <Card>
      <CardHeader title="Savings goals" icon={<Target className="h-5 w-5" />} action={<Link to="/goals" className="text-sm text-brand">All</Link>} />
      {open.length === 0 ? (
        <p className="text-sm text-muted">{goals.length ? 'All goals achieved - well done!' : <>No goals yet. <Link to="/goals" className="text-brand">Start one</Link>.</>}</p>
      ) : (
        <ul className="flex flex-col gap-4">
          {open.map((g) => (
            <li key={g.id}>
              <div className="mb-1 flex items-center justify-between gap-2 text-sm">
                <span className="truncate font-medium">{g.name}</span>
                <Badge tone={STATUS_TONE[g.status]}>{STATUS_LABEL[g.status]}</Badge>
              </div>
              <ProgressBar value={g.percent} tone={STATUS_TONE[g.status]} label={`${g.name} progress`} />
              <p className="mt-1 text-xs text-muted">{formatPercent(g.percent)} - save {formatLKR(g.requiredPerMonth, { whole: true })}/month</p>
            </li>
          ))}
        </ul>
      )}
    </Card>
  );
}
