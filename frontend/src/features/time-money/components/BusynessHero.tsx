import { Activity } from 'lucide-react';
import { busyLevel, type BusyDay } from '../api';

const DAY = new Intl.DateTimeFormat('en', { weekday: 'short' });
const PARTS = [
  { key: 'scheduled', label: 'Scheduled', weight: '40%' },
  { key: 'work', label: 'Shifts', weight: '20%' },
  { key: 'deadlines', label: 'Deadlines', weight: '25%' },
  { key: 'late', label: 'Late nights', weight: '15%' },
] as const;

/** E25-01 today's busyness, what it is made of, and the next two weeks. */
export function BusynessHero({ today, days }: { today: BusyDay; days: BusyDay[] }) {
  const level = busyLevel(today.busyness);
  return (
    <section aria-label="Busyness" className="relative mb-6 overflow-hidden rounded-3xl bg-gradient-to-br from-sky-700 via-indigo-700 to-violet-700 p-6 text-white shadow-glow sm:p-8">
      <div className="pointer-events-none absolute -right-16 -top-20 h-64 w-64 rounded-full bg-white/10 blur-2xl" aria-hidden />
      <div className="relative grid gap-8 lg:grid-cols-[auto_1fr] lg:items-center">
        <div className="flex items-center gap-5">
          <div className="relative grid h-32 w-32 place-items-center rounded-full" style={{ background: `conic-gradient(rgb(255 255 255 / .95) ${today.busyness * 3.6}deg, rgb(255 255 255 / .15) 0)` }}>
            <div className="grid h-24 w-24 place-items-center rounded-full bg-indigo-800/90 text-center">
              <div><p className="text-3xl font-extrabold">{today.busyness}</p><p className="text-[10px] uppercase tracking-wide text-white/75">of 100</p></div>
            </div>
          </div>
          <div>
            <p className="flex items-center gap-2 text-sm text-white/85"><Activity className="h-4 w-4" aria-hidden />Today</p>
            <p className="text-2xl font-bold">{level.label}</p>
            <dl className="mt-2 grid grid-cols-2 gap-x-4 gap-y-1 text-xs">
              {PARTS.map((p) => (
                <div key={p.key} className="flex justify-between gap-2"><dt className="text-white/75">{p.label} <span className="opacity-70">{p.weight}</span></dt><dd className="font-semibold">{Math.round(today.parts[p.key] * 100)}%</dd></div>
              ))}
            </dl>
          </div>
        </div>
        <div aria-label="Busyness of the next 14 days" className="flex items-end gap-1.5 overflow-x-auto pb-1">
          {days.map((d, i) => (
            <div key={d.date} className="flex w-9 shrink-0 flex-col items-center gap-1" title={`${d.date}: ${d.busyness}/100`}>
              <span className="text-[11px] font-bold">{d.busyness}</span>
              <div className="flex h-24 w-full items-end rounded-lg bg-white/10">
                <div className={`w-full rounded-lg ${d.busyness >= 70 ? 'bg-rose-300' : d.busyness >= 50 ? 'bg-amber-200' : 'bg-white/90'}`} style={{ height: `${Math.max(4, d.busyness)}%` }} />
              </div>
              <span className="text-[10px] text-white/80">{i === 0 ? 'Today' : DAY.format(new Date(d.date))}</span>
            </div>
          ))}
        </div>
      </div>
    </section>
  );
}
