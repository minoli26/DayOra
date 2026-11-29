import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { PiggyBank } from 'lucide-react';
import { Card, CardHeader, ProgressBar } from '@/components/ui';
import { formatLKR, formatPercent } from '@/lib/format';
import { budgetApi } from '../api';

/** Today dashboard: the three budgets closest to their limit. */
export function BudgetsWidget() {
  const { data: budgets = [] } = useQuery({ queryKey: ['budgets'], queryFn: budgetApi.list });
  const top = budgets.filter((b) => b.active).slice(0, 3);
  return (
    <Card>
      <CardHeader title="Budgets" icon={<PiggyBank className="h-5 w-5" />} action={<Link to="/budgets" className="text-sm text-brand">All</Link>} />
      {top.length === 0 ? (
        <p className="text-sm text-muted">No budgets yet. <Link to="/budgets" className="text-brand">Create one</Link> to get alerts before you overspend.</p>
      ) : (
        <ul className="flex flex-col gap-4">
          {top.map((b) => (
            <li key={b.id}>
              <div className="mb-1 flex justify-between text-sm">
                <span className="font-medium">{b.categoryName}</span>
                <span className="text-muted">{formatLKR(b.spent, { whole: true })} / {formatLKR(b.available, { whole: true })} ({formatPercent(b.percentUsed)})</span>
              </div>
              <ProgressBar value={b.percentUsed} label={`${b.categoryName} budget`} />
            </li>
          ))}
        </ul>
      )}
    </Card>
  );
}
