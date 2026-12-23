import { PolarAngleAxis, PolarGrid, PolarRadiusAxis, Radar, RadarChart, ResponsiveContainer } from 'recharts';
import { ArrowDownRight, ArrowUpRight, Minus } from 'lucide-react';
import { formatDate } from '@/lib/format';
import { DIMENSIONS, ORDER, scoreLevel, type WeekResult } from '../api';

/** E26-04 the score as a ring, the change since last week and the four dimensions as a radar. */
export function BalanceHero({ week, change, isCurrent }: { week: WeekResult; change: number | null; isCurrent: boolean }) {
  const score = week.score ?? 0;
  const level = scoreLevel(score);
  const radar = ORDER.map((d) => ({ name: DIMENSIONS[d].label, score: week.dimensions.find((x) => x.dimension === d)?.score ?? 0 }));
  const range = `${formatDate(week.weekStart, { weekday: 'short', day: 'numeric', month: 'short' })} – ${formatDate(week.until, { weekday: 'short', day: 'numeric', month: 'short' })}`;
  return (
    <section aria-label="Life Balance Score" className="relative mb-6 overflow-hidden rounded-3xl bg-gradient-to-br from-fuchsia-700 via-violet-700 to-indigo-700 p-6 text-white shadow-glow sm:p-8">
      <div className="pointer-events-none absolute -left-20 -top-24 h-72 w-72 rounded-full bg-white/10 blur-2xl" aria-hidden />
      <div className="pointer-events-none absolute -bottom-24 right-10 h-64 w-64 rounded-full bg-pink-400/20 blur-3xl" aria-hidden />
      <div className="relative grid gap-8 lg:grid-cols-[1fr_320px] lg:items-center">
        <div className="flex flex-wrap items-center gap-6">
          <div className="relative grid h-40 w-40 shrink-0 place-items-center rounded-full" style={{ background: `conic-gradient(rgb(255 255 255 / .95) ${score * 3.6}deg, rgb(255 255 255 / .15) 0)` }}>
            <div className="grid h-32 w-32 place-items-center rounded-full bg-violet-800/90 text-center">
              <div><p className="text-5xl font-extrabold leading-none">{week.score ?? '–'}</p><p className="mt-1 text-[11px] uppercase tracking-wide text-white/75">of 100</p></div>
            </div>
          </div>
          <div className="min-w-0">
            <p className="text-sm text-white/80">{isCurrent ? 'This week so far' : 'Last week'} · {range}</p>
            <p className="mt-1 text-3xl font-bold">{level.label}</p>
            {change !== null && (
              <p className="mt-3 inline-flex items-center gap-1.5 rounded-full bg-white/15 px-3 py-1 text-sm font-semibold backdrop-blur">
                {change > 0 ? <ArrowUpRight className="h-4 w-4" aria-hidden /> : change < 0 ? <ArrowDownRight className="h-4 w-4" aria-hidden /> : <Minus className="h-4 w-4" aria-hidden />}
                {change > 0 ? `+${change}` : change} since the week before
              </p>
            )}
            <ul className="mt-4 flex flex-wrap gap-2" aria-label="Dimension scores">
              {ORDER.map((d) => {
                const s = week.dimensions.find((x) => x.dimension === d)?.score;
                return (
                  <li key={d} className="flex items-center gap-2 rounded-xl bg-white/10 px-3 py-1.5 text-sm">
                    <span className="h-2.5 w-2.5 rounded-full" style={{ background: DIMENSIONS[d].color }} aria-hidden />
                    {DIMENSIONS[d].label} <strong>{s ?? 'no data'}</strong>
                  </li>
                );
              })}
            </ul>
          </div>
        </div>
        <div className="h-64" aria-hidden>
          <ResponsiveContainer width="100%" height="100%">
            <RadarChart data={radar} outerRadius="66%" margin={{ top: 10, right: 40, bottom: 10, left: 40 }}>
              <PolarGrid stroke="rgba(255,255,255,.3)" />
              <PolarAngleAxis dataKey="name" tick={{ fill: 'rgba(255,255,255,.9)', fontSize: 12, fontWeight: 600 }} />
              <PolarRadiusAxis domain={[0, 100]} tick={false} axisLine={false} />
              <Radar dataKey="score" stroke="#fff" strokeWidth={2} fill="#fff" fillOpacity={0.3} />
            </RadarChart>
          </ResponsiveContainer>
        </div>
      </div>
    </section>
  );
}
