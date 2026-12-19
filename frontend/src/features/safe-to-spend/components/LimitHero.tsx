import { CalendarClock, ReceiptText } from 'lucide-react';
import { cn } from '@/lib/cn';
import { formatLKR } from '@/lib/format';
import type { SafeToSpend } from '../api';
import { untilIncome } from '../utils';

/** The one number of this page, with how much of it is already gone today. */
export function LimitHero({ s }: { s: SafeToSpend }) {
  const perDay = Number(s.perDay);
  const spent = Number(s.spentToday);
  const short = Number(s.shortfall) > 0;
  const left = perDay - spent;
  const used = perDay > 0 ? Math.min(100, (spent / perDay) * 100) : 100;
  const status = short ? 'Do not spend today. Your bills and savings need more than you have.'
    : left < 0 ? `You are ${formatLKR(-left, { whole: true })} over today's limit. Try to spend less tomorrow.`
    : `You can still spend ${formatLKR(left, { whole: true })} today.`;
  return (
    <section aria-label="Daily limit" className={cn('relative overflow-hidden rounded-3xl bg-gradient-to-br p-6 text-white shadow-glow sm:p-8',
      short ? 'from-rose-700 to-red-800' : left < 0 ? 'from-amber-700 to-orange-800' : 'from-teal-700 to-emerald-800')}>
      <div className="pointer-events-none absolute -right-16 -top-20 h-64 w-64 rounded-full bg-white/10 blur-2xl" aria-hidden />
      <div className="relative">
        <p className="text-sm font-medium text-white/90">You can spend</p>
        <p className="mt-1 text-5xl font-extrabold tracking-tight sm:text-6xl">
          {formatLKR(perDay, { whole: true })}<span className="ml-2 text-lg font-semibold text-white/90">a day</span>
        </p>
        <p className="mt-3 font-semibold">{status}</p>
        <div className="mt-4 h-3 max-w-xl overflow-hidden rounded-full bg-white/20" role="progressbar" aria-label="Spent today" aria-valuenow={Math.round(used)} aria-valuemin={0} aria-valuemax={100}>
          <div className="h-full rounded-full bg-white" style={{ width: `${used}%` }} />
        </div>
        <ul className="mt-4 flex flex-wrap gap-x-6 gap-y-2 text-sm text-white/95">
          <li className="flex items-center gap-2"><ReceiptText className="h-4 w-4" aria-hidden />{formatLKR(spent, { whole: true })} spent today</li>
          <li className="flex items-center gap-2"><CalendarClock className="h-4 w-4" aria-hidden />{untilIncome(s)}</li>
        </ul>
      </div>
    </section>
  );
}
