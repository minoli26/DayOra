import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { Plus, Wallet } from 'lucide-react';
import { Button, Card, CardHeader, ProgressBar } from '@/components/ui';
import { formatLKR, formatPercent, isoDate, startOfMonth } from '@/lib/format';
import { budgetApi, type Budget } from '@/features/budgets/api';
import { txApi } from '../api';
import { useWallets } from '../hooks';
import { QuickAdd } from '../components/QuickAdd';
import { TransactionForm } from '../components/TransactionForm';

/** The overall budget when there is one, otherwise the budget closest to its limit. */
function mainBudget(budgets: Budget[]): Budget | undefined {
  const active = budgets.filter((b) => b.active);
  return active.find((b) => b.categoryId === null) ?? [...active].sort((a, b) => b.percentUsed - a.percentUsed)[0];
}

/** Today dashboard: balance, spent today / this month, budget status and one-tap quick add (E20-02). */
export function MoneyWidget() {
  const today = isoDate();
  const { data: wallets } = useWallets();
  const { data: todayTotals } = useQuery({
    queryKey: ['transactions', 'summary', today, today],
    queryFn: () => txApi.summary(today, today),
  });
  const { data: monthTotals } = useQuery({
    queryKey: ['transactions', 'summary', startOfMonth(), today],
    queryFn: () => txApi.summary(startOfMonth(), today),
  });
  const { data: budgets } = useQuery({ queryKey: ['budgets'], queryFn: budgetApi.list });
  const budget = mainBudget(budgets ?? []);
  const [adding, setAdding] = useState(false);

  return (
    <Card>
      <CardHeader title="Money today" icon={<Wallet className="h-5 w-5" />}
                  action={<Button size="sm" icon={<Plus className="h-4 w-4" />} onClick={() => setAdding(true)}>Add</Button>} />
      <div className="grid grid-cols-3 gap-3">
        <div>
          <p className="text-xs text-muted">Balance</p>
          <p className="text-lg font-semibold">{formatLKR(wallets?.totalBalance ?? 0, { whole: true })}</p>
        </div>
        <div>
          <p className="text-xs text-muted">Spent today</p>
          <p className="text-lg font-semibold">{formatLKR(todayTotals?.expense ?? 0, { whole: true })}</p>
        </div>
        <div>
          <p className="text-xs text-muted">This month</p>
          <p className="text-lg font-semibold">{formatLKR(monthTotals?.expense ?? 0, { whole: true })}</p>
        </div>
      </div>
      {budget && (
        <div className="mt-4">
          <div className="mb-1 flex justify-between gap-2 text-sm">
            <span className="truncate font-medium">{budget.categoryId ? `${budget.categoryName} budget` : `${budget.period === 'WEEKLY' ? 'Weekly' : 'Monthly'} budget`}</span>
            <span className={budget.status === 'OVER' ? 'text-danger' : 'text-muted'}>
              {budget.remaining >= 0 ? `${formatLKR(budget.remaining, { whole: true })} left` : `${formatLKR(-budget.remaining, { whole: true })} over`} ({formatPercent(budget.percentUsed)})
            </span>
          </div>
          <ProgressBar value={budget.percentUsed} label="Budget used" />
        </div>
      )}
      <div className="mt-4"><QuickAdd /></div>
      <Link to="/transactions" className="mt-3 inline-block text-sm text-brand">View all transactions</Link>
      <TransactionForm open={adding} onClose={() => setAdding(false)} />
    </Card>
  );
}
