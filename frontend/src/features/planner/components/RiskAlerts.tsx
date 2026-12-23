import { CalendarClock, TriangleAlert } from 'lucide-react';
import { formatDate } from '@/lib/format';
import { hours, type PlanItem } from '../api';

/** E24-06 deadlines that need more study than the free time left before them. */
export function RiskAlerts({ items }: { items: PlanItem[] }) {
  const risky = items.filter((i) => i.risk.level === 'HIGH');
  if (risky.length === 0) return null;
  return (
    <section aria-label="Deadlines at risk" className="mb-6 space-y-3">
      {risky.map((i) => (
        <div key={i.id} role="alert" className="flex flex-wrap items-start gap-4 rounded-2xl border border-rose-300/60 bg-gradient-to-r from-rose-50 to-orange-50 p-4 dark:border-rose-500/30 dark:from-rose-950/40 dark:to-orange-950/30">
          <span className="grid h-10 w-10 shrink-0 place-items-center rounded-xl bg-rose-600 text-white shadow-sm"><TriangleAlert className="h-5 w-5" aria-hidden /></span>
          <div className="min-w-0 flex-1">
            <p className="font-semibold text-rose-900 dark:text-rose-100">{i.title} may not get done in time</p>
            <p className="mt-0.5 text-sm text-rose-800/90 dark:text-rose-200/90">
              It needs about <strong>{hours(i.risk.unplannedMinutes)}</strong> more, but you only have <strong>{hours(i.risk.usableMinutes)}</strong> of usable free time
              before {formatDate(i.deadline, { weekday: 'short', day: 'numeric', month: 'short' })}. Add {i.risk.extraBlocks} extra study {i.risk.extraBlocks === 1 ? 'block' : 'blocks'}, free up time, or ask for an extension early.
            </p>
          </div>
          <span className="inline-flex items-center gap-1 rounded-full bg-rose-600/10 px-2.5 py-1 text-xs font-bold text-rose-700 dark:text-rose-200">
            <CalendarClock className="h-3.5 w-3.5" aria-hidden />{Math.round(i.risk.risk * 100)}% of usable time
          </span>
        </div>
      ))}
    </section>
  );
}
