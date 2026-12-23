import { TrendingDown, TrendingUp } from 'lucide-react';
import { Card, CardHeader, EmptyState } from '@/components/ui';
import { formatLKR } from '@/lib/format';
import { fallingOnBusyDays, risingOnBusyDays, type CategoryCorrelation } from '../api';

/** E25-02 in plain words: what costs more on a busy day than on a calm one, with the two daily amounts side by side. */
export function SpendingShifts({ items }: { items: CategoryCorrelation[] }) {
  const up = risingOnBusyDays(items).slice(0, 5);
  const down = fallingOnBusyDays(items).slice(0, 2);
  return (
    <Card>
      <CardHeader title="Where the extra money goes" icon={<TrendingUp className="h-5 w-5" />}
        subtitle="Average spent a day on busy days compared with calm days. Only links DayOra is sure about are shown." />
      {up.length + down.length === 0 ? (
        <EmptyState icon={<TrendingUp className="h-6 w-6" />} title="Not enough data yet" description="After about a month of expenses DayOra can tell which spending follows your busy days." />
      ) : (
        <ul className="space-y-4">
          {[...up, ...down].map((c) => {
            const busy = Math.round(c.busyDayAverage ?? 0);
            const calm = Math.round(c.calmDayAverage ?? 0);
            const max = Math.max(busy, calm, 1);
            const more = busy >= calm;
            return (
              <li key={c.categoryId}>
                <div className="flex flex-wrap items-baseline justify-between gap-2">
                  <p className="font-semibold">{c.category}{c.parent && <span className="ml-1 text-xs font-normal text-muted">in {c.parent}</span>}</p>
                  <span className={`inline-flex items-center gap-1 text-xs font-bold ${more ? 'text-rose-600 dark:text-rose-300' : 'text-emerald-600 dark:text-emerald-300'}`}>
                    {more ? <TrendingUp className="h-3.5 w-3.5" aria-hidden /> : <TrendingDown className="h-3.5 w-3.5" aria-hidden />}
                    {more ? '+' : '-'}{formatLKR(Math.abs(busy - calm))} on busy days
                  </span>
                </div>
                <div className="mt-1.5 space-y-1 text-xs">
                  <Bar label="Busy day" value={busy} width={(busy / max) * 100} className="bg-gradient-to-r from-amber-400 to-rose-500" />
                  <Bar label="Calm day" value={calm} width={(calm / max) * 100} className="bg-gradient-to-r from-emerald-400 to-teal-500" />
                </div>
              </li>
            );
          })}
        </ul>
      )}
    </Card>
  );
}

function Bar({ label, value, width, className }: { label: string; value: number; width: number; className: string }) {
  return (
    <div className="flex items-center gap-2">
      <span className="w-16 shrink-0 text-muted">{label}</span>
      <div className="h-2.5 flex-1 rounded-full bg-surface-2"><div className={`h-full rounded-full ${className}`} style={{ width: `${Math.max(2, width)}%` }} /></div>
      <span className="w-20 shrink-0 text-right font-semibold">{formatLKR(value)}</span>
    </div>
  );
}
