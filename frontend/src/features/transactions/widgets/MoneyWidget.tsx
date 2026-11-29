import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { Plus, Wallet } from 'lucide-react';
import { Button, Card, CardHeader } from '@/components/ui';
import { formatLKR, isoDate, startOfMonth } from '@/lib/format';
import { txApi } from '../api';
import { useWallets } from '../hooks';
import { QuickAdd } from '../components/QuickAdd';
import { TransactionForm } from '../components/TransactionForm';

/** Today dashboard: balance, spent today / this month and one-tap quick add (feeds E20-02 later). */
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
      <div className="mt-4"><QuickAdd /></div>
      <Link to="/transactions" className="mt-3 inline-block text-sm text-brand">View all transactions</Link>
      <TransactionForm open={adding} onClose={() => setAdding(false)} />
    </Card>
  );
}
