import { useMutation, useQueryClient } from '@tanstack/react-query';
import { CalendarClock, CheckCircle2, Lightbulb, PiggyBank } from 'lucide-react';
import { Button, ErrorBanner } from '@/components/ui';
import { formatDate, formatLKR } from '@/lib/format';
import { timeMoneyApi, timeMoneyKey, type HeavyWeek } from '../api';

/** E25-04 "In similar weeks you spent Rs. X more", tips, and the one-tap reserve. */
export function HeavyWeekBanner({ heavy }: { heavy: HeavyWeek }) {
  const qc = useQueryClient();
  const w = heavy.warning;
  const reserve = useMutation({
    mutationFn: () => timeMoneyApi.reserve(w.weekStart),
    onSuccess: () => { qc.invalidateQueries({ queryKey: timeMoneyKey }); qc.invalidateQueries({ queryKey: ['savings'] }); qc.invalidateQueries({ queryKey: ['cashflow'] }); },
  });
  const done = heavy.reserved != null && heavy.reserved >= w.reserve;
  return (
    <section aria-label="Heavy week ahead" className="relative mb-6 overflow-hidden rounded-3xl bg-gradient-to-br from-orange-600 via-rose-600 to-fuchsia-700 p-6 text-white shadow-glow sm:p-8">
      <div className="pointer-events-none absolute -right-16 -top-20 h-64 w-64 rounded-full bg-white/10 blur-2xl" aria-hidden />
      <div className="relative grid gap-6 lg:grid-cols-[1fr_auto] lg:items-center">
        <div>
          <p className="flex items-center gap-2 text-sm font-medium text-white/85">
            <CalendarClock className="h-4 w-4" aria-hidden />
            Heavy week ahead · {formatDate(w.weekStart, { weekday: 'short', day: 'numeric', month: 'short' })} - {formatDate(heavy.weekEnd, { weekday: 'short', day: 'numeric', month: 'short' })}
          </p>
          <p className="mt-2 text-3xl font-extrabold tracking-tight sm:text-4xl">In similar weeks you spent {formatLKR(w.extra)} more</p>
          <p className="mt-2 max-w-2xl text-white/90">
            This week looks {Math.round(w.busyness)}/100 busy against your usual {Math.round(w.usualBusyness)}. Your {w.similarWeeks} busiest weeks cost {formatLKR(w.similarSpending)} each, the others {formatLKR(w.otherSpending)}.
          </p>
          <ul className="mt-4 space-y-1.5 text-sm">
            {heavy.tips.map((t) => <li key={t} className="flex gap-2"><Lightbulb className="mt-0.5 h-4 w-4 shrink-0 text-amber-200" aria-hidden />{t}</li>)}
          </ul>
        </div>
        <div className="rounded-2xl bg-white/10 p-5 text-center ring-1 ring-white/20 lg:min-w-60">
          <PiggyBank className="mx-auto h-8 w-8" aria-hidden />
          <p className="mt-2 text-sm text-white/85">Suggested reserve</p>
          <p className="text-3xl font-extrabold">{formatLKR(w.reserve)}</p>
          {done ? (
            <p className="mt-3 inline-flex items-center gap-1.5 rounded-full bg-white/20 px-3 py-1.5 text-sm font-semibold"><CheckCircle2 className="h-4 w-4" aria-hidden />Reserved in savings</p>
          ) : (
            <Button variant="secondary" className="mt-3 w-full" loading={reserve.isPending} onClick={() => reserve.mutate()}>Reserve {formatLKR(w.reserve)}</Button>
          )}
          <p className="mt-2 text-[11px] text-white/75">Kept in a savings goal so safe-to-spend leaves it alone.</p>
        </div>
      </div>
      {reserve.error && <div className="relative mt-3 rounded-xl bg-white/95 text-fg"><ErrorBanner error={reserve.error} /></div>}
    </section>
  );
}
