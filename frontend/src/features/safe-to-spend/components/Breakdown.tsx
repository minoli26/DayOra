import { Link } from 'react-router-dom';
import { Calculator, PiggyBank, Receipt, ShieldCheck, Target, Wallet, type LucideIcon } from 'lucide-react';
import { Card, CardHeader } from '@/components/ui';
import { cn } from '@/lib/cn';
import { formatLKR } from '@/lib/format';
import type { SafeToSpend } from '../api';

interface Row { icon: LucideIcon; label: string; value: number; link?: string }

/** The sum behind the daily limit, line by line (E22-01). */
export function Breakdown({ s }: { s: SafeToSpend }) {
  const short = Number(s.shortfall) > 0;
  const keep: Row[] = [
    { icon: Receipt, label: 'Bills before your next income', value: s.fixedPayments, link: '/bills' },
    { icon: PiggyBank, label: 'Money reserved for later bills', value: s.reserved, link: '/insights?tab=first' },
    { icon: Target, label: 'Saved for goals', value: s.savings, link: '/goals' },
    { icon: ShieldCheck, label: 'Safety buffer', value: s.buffer },
  ];
  const money = (n: number) => formatLKR(n, { whole: true });
  return (
    <Card>
      <CardHeader title="Where the number comes from" subtitle="Your money, minus what is already promised" icon={<Calculator className="h-5 w-5" />} />
      <dl className="flex flex-col gap-1 text-sm">
        <div className="flex items-center gap-3 rounded-xl bg-surface-2 p-3 font-semibold">
          <Wallet className="h-4 w-4 text-brand" aria-hidden />
          <dt className="flex-1">Balance of your wallets</dt>
          <dd className="tabular-nums">{money(s.balance)}</dd>
        </div>
        {keep.map(({ icon: Icon, label, value, link }) => (
          <div key={label} className={cn('flex items-center gap-3 px-3 py-2', Number(value) === 0 && 'text-muted')}>
            <Icon className="h-4 w-4 shrink-0 text-muted" aria-hidden />
            <dt className="flex-1">{link ? <Link to={link} className="hover:underline">{label}</Link> : label}</dt>
            <dd className="font-medium tabular-nums">{Number(value) === 0 ? money(0) : `- ${money(value)}`}</dd>
          </div>
        ))}
        <div className={cn('flex items-center gap-3 rounded-xl p-3 font-semibold', short ? 'bg-danger/10 text-danger' : 'bg-success/10 text-success')}>
          <dt className="flex-1">{short ? 'Missing' : 'Free to spend'}</dt>
          <dd className="tabular-nums">{money(short ? s.shortfall : s.available)}</dd>
        </div>
      </dl>
      <p className="mt-3 text-center text-sm text-muted">
        Shared over {s.days} day{s.days === 1 ? '' : 's'} = <b className="text-fg">{money(s.perDay)} a day</b>
      </p>
    </Card>
  );
}
