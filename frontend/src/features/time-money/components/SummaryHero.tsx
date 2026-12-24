import { Activity, Wallet } from 'lucide-react';
import { formatLKR } from '@/lib/format';
import { busyLevel, busyReasons, extraOnBusyDays, type BusyDay, type CategoryCorrelation } from '../api';

/**
 * E25 the main finding in plain words: how much more a busy day costs and on what, next to how busy today is.
 * The statistics behind it are further down the page for whoever wants them.
 */
export function SummaryHero({ today, correlations }: { today: BusyDay; correlations: CategoryCorrelation[] }) {
  const { extra, top } = extraOnBusyDays(correlations);
  const level = busyLevel(today.busyness);
  const reasons = busyReasons(today);
  return (
    <section aria-label="Time and money summary" className="relative mb-6 overflow-hidden rounded-3xl bg-gradient-to-br from-sky-700 via-indigo-700 to-violet-700 p-6 text-white shadow-glow sm:p-8">
      <div className="pointer-events-none absolute -right-16 -top-20 h-64 w-64 rounded-full bg-white/10 blur-2xl" aria-hidden />
      <div className="relative grid gap-8 lg:grid-cols-[1fr_auto] lg:items-center">
        <div>
          <p className="flex items-center gap-2 text-sm font-medium text-white/90"><Wallet className="h-4 w-4" aria-hidden />What DayOra found</p>
          {top.length > 0 ? (
            <>
              <p className="mt-2 text-3xl font-extrabold tracking-tight sm:text-4xl">On busy days you spend about {formatLKR(extra)} more</p>
              <p className="mt-2 max-w-xl text-white/90">
                Mostly on {top.map((c) => c.category).join(', ').replace(/, ([^,]*)$/, ' and $1')}. Plan for it on busy days and the money lasts longer.
              </p>
            </>
          ) : (
            <>
              <p className="mt-2 text-3xl font-extrabold tracking-tight sm:text-4xl">No clear link yet</p>
              <p className="mt-2 max-w-xl text-white/90">Your spending does not change much with how busy you are, or there is not enough data yet. DayOra keeps checking as you add expenses.</p>
            </>
          )}
        </div>
        <div aria-label="Busyness" className="flex items-center gap-4 rounded-3xl bg-black/15 p-4 ring-1 ring-white/20 lg:min-w-72">
          <div className="relative grid h-24 w-24 shrink-0 place-items-center rounded-full" style={{ background: `conic-gradient(rgb(255 255 255 / .95) ${today.busyness * 3.6}deg, rgb(255 255 255 / .18) 0)` }}>
            <div className="grid h-[4.5rem] w-[4.5rem] place-items-center rounded-full bg-indigo-800/90 text-center">
              <div><p className="text-2xl font-extrabold">{today.busyness}</p><p className="text-[9px] uppercase tracking-wide text-white/90">of 100</p></div>
            </div>
          </div>
          <div className="min-w-0">
            <p className="flex items-center gap-1.5 text-xs text-white/90"><Activity className="h-3.5 w-3.5" aria-hidden />Today</p>
            <p className="text-xl font-bold">{level.label}</p>
            {reasons.length > 0 && <p className="mt-1 text-xs text-white/90">{reasons.join(' · ')}</p>}
          </div>
        </div>
      </div>
    </section>
  );
}
