import { Link } from 'react-router-dom';
import { Card, CardHeader } from '@/components/ui';
import { formatLKR } from '@/lib/format';
import type { SafeToSpend } from '../api';

/** The sum behind the daily limit, line by line (E22-01). */
export function Breakdown({ s }: { s: SafeToSpend }) {
  const rows = [
    { label: 'Balance of your wallets', value: s.balance, sign: '' },
    { label: 'Bills before your next income', value: s.fixedPayments, sign: '- ', link: '/bills' },
    { label: 'Money reserved for later bills', value: s.reserved, sign: '- ', link: '/insights?tab=first' },
    { label: 'Saved for goals', value: s.savings, sign: '- ', link: '/goals' },
    { label: 'Safety buffer', value: s.buffer, sign: '- ' },
  ];
  return (
    <Card>
      <CardHeader title="How it is calculated" />
      <dl className="flex flex-col gap-2 text-sm">
        {rows.map((r) => (
          <div key={r.label} className="flex justify-between gap-3">
            <dt className="text-muted">{r.link ? <Link to={r.link} className="hover:underline">{r.label}</Link> : r.label}</dt>
            <dd className="font-medium tabular-nums">{r.sign}{formatLKR(r.value)}</dd>
          </div>
        ))}
        <div className="flex justify-between gap-3 border-t border-border pt-2 font-semibold">
          <dt>{Number(s.shortfall) > 0 ? 'Missing' : 'Free to spend'}</dt>
          <dd className="tabular-nums">{formatLKR(Number(s.shortfall) > 0 ? s.shortfall : s.available)}</dd>
        </div>
        <div className="flex justify-between gap-3 text-muted">
          <dt>Divided by {s.days} day{s.days === 1 ? '' : 's'}</dt>
          <dd className="tabular-nums">{formatLKR(s.perDay)} a day</dd>
        </div>
      </dl>
    </Card>
  );
}
