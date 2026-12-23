import { Link2, Link2Off } from 'lucide-react';
import { Badge, Card, CardHeader, EmptyState } from '@/components/ui';
import { formatLKR } from '@/lib/format';
import { STRENGTH_LABEL, type CategoryCorrelation } from '../api';

/** E25-02 Pearson r per category, only trusted with enough days and p < 0.05. */
export function CorrelationList({ items, historyDays }: { items: CategoryCorrelation[]; historyDays: number }) {
  const shown = items.slice(0, 8);
  return (
    <Card>
      <CardHeader title="What you spend more on when busy" subtitle={`Pearson correlation of daily busyness and spending, last ${historyDays} days`} icon={<Link2 className="h-5 w-5" />} />
      {shown.length === 0 ? (
        <EmptyState icon={<Link2Off className="h-6 w-6" />} title="Not enough data yet" description="After about a month of expenses DayOra can tell which spending follows your busy days." />
      ) : (
        <ul className="space-y-3">
          {shown.map((c) => {
            const r = c.result.r;
            const width = Math.min(50, Math.abs(r) * 50);
            return (
              <li key={c.categoryId} className={`rounded-2xl border p-3 ${c.result.usable ? 'border-border/70 bg-surface' : 'border-dashed border-border/60 bg-surface-2/40 opacity-80'}`}>
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <p className="font-semibold">{c.category}{c.parent && <span className="ml-1 text-xs font-normal text-muted">in {c.parent}</span>}</p>
                  {c.result.usable
                    ? <Badge tone={r > 0 ? 'warning' : 'success'}>{STRENGTH_LABEL[c.result.strength]} · r = {r.toFixed(2)}</Badge>
                    : <Badge>Not enough evidence</Badge>}
                </div>
                <div className="relative mt-2 h-2 rounded-full bg-border/50" aria-label={`Correlation ${r.toFixed(2)}`}>
                  <span className="absolute left-1/2 top-[-3px] h-3.5 w-px bg-muted" aria-hidden />
                  <span className={`absolute top-0 h-2 rounded-full ${r >= 0 ? 'bg-gradient-to-r from-amber-400 to-rose-500' : 'bg-gradient-to-l from-emerald-400 to-teal-500'}`}
                    style={r >= 0 ? { left: '50%', width: `${width}%` } : { right: '50%', width: `${width}%` }} />
                </div>
                <p className="mt-2 text-xs text-muted">
                  {c.busyDayAverage != null && c.calmDayAverage != null && <>Busy days <strong className="text-fg">{formatLKR(c.busyDayAverage)}</strong> a day, calm days <strong className="text-fg">{formatLKR(c.calmDayAverage)}</strong> · </>}
                  p = {c.result.p < 0.001 ? '< 0.001' : c.result.p.toFixed(3)} · {c.result.days} days, {c.result.spendingDays} with spending
                </p>
              </li>
            );
          })}
        </ul>
      )}
    </Card>
  );
}
