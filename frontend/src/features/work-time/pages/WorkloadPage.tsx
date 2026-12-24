import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Bar, BarChart, CartesianGrid, Legend, ReferenceLine, Tooltip, XAxis, YAxis } from 'recharts';
import { AlertTriangle, CheckCircle2, ChevronLeft, ChevronRight, Gauge, Layers, MoveRight, Pencil, TrendingUp, type LucideIcon } from 'lucide-react';
import { Button, ChartCard, ErrorBanner, Input, PageHeader, Spinner } from '@/components/ui';
import { cn } from '@/lib/cn';
import { chartColors } from '@/lib/chartColors';
import { formatDate, isoDate } from '@/lib/format';
import { CATEGORIES, CATEGORY_LABEL, DAY_NAMES, addDays, categoryColors, hoursText, mondayOf, workTimeApi } from '../api';

const h = (m: number) => Math.round((m / 60) * 10) / 10;

interface Status { label: string; icon: LucideIcon; box: string }
const OVER: Status = { label: 'Too much this week', icon: AlertTriangle, box: 'bg-gradient-to-br from-rose-700 via-red-700 to-orange-700' };
const NEAR: Status = { label: 'Nearly full', icon: TrendingUp, box: 'bg-gradient-to-br from-amber-700 via-orange-700 to-rose-700' };
const OK: Status = { label: 'Comfortable week', icon: CheckCircle2, box: 'bg-gradient-to-br from-emerald-700 via-teal-700 to-cyan-800' };

/** E16-05: classes, study, work and personal time for one week against a weekly limit. */
export function WorkloadPage() {
  const qc = useQueryClient();
  const [monday, setMonday] = useState(() => mondayOf(new Date()));
  const weekStart = isoDate(monday);
  const workload = useQuery({ queryKey: ['work-time', 'workload', weekStart], queryFn: () => workTimeApi.workload(weekStart) });
  const [limit, setLimit] = useState('');
  const [editing, setEditing] = useState(false);
  const saveLimit = useMutation({ mutationFn: () => workTimeApi.setLimit(Number(limit)), onSuccess: () => { setLimit(''); setEditing(false); qc.invalidateQueries({ queryKey: ['work-time', 'workload'] }); } });
  const w = workload.data;
  const c = chartColors();
  const cc = categoryColors();
  const limitBad = limit !== '' && !(Number(limit) >= 5 && Number(limit) <= 120);

  const status = !w ? null : w.overloaded ? OVER : w.percent >= 85 ? NEAR : OK;
  const left = w ? w.limitHours * 60 - w.totalMinutes : 0;
  const scale = w ? Math.max(w.totalMinutes, w.limitHours * 60, 1) : 1;
  const busiest = w ? w.days.reduce((a, b) => (b.totalMinutes > a.totalMinutes ? b : a), w.days[0]) : undefined;
  const busiestIndex = w && busiest ? w.days.indexOf(busiest) : -1;

  return (
    <div>
      <PageHeader title="Workload" description="Everything that takes your time in one place, so you can spot an overloaded week early."
        guide={[
          { icon: Layers, title: 'Everything counts', text: 'Classes, study sessions, work shifts and meetings, and personal plans from your calendar.' },
          { icon: Gauge, title: 'Your weekly limit', text: 'Choose how many hours a week feel right. DayOra compares every week with it.' },
          { icon: MoveRight, title: 'Too much? Move something', text: 'Study sessions and personal plans are the easiest to move to a calmer week.' },
        ]} />
      <div className="mb-4 flex items-center gap-2">
        <Button variant="ghost" size="icon" aria-label="Previous week" onClick={() => setMonday(addDays(monday, -7))}><ChevronLeft className="h-4 w-4" /></Button>
        <span className="font-medium">Week of {formatDate(monday, { day: 'numeric', month: 'short', year: 'numeric' })}</span>
        <Button variant="ghost" size="icon" aria-label="Next week" onClick={() => setMonday(addDays(monday, 7))}><ChevronRight className="h-4 w-4" /></Button>
      </div>
      <ErrorBanner error={workload.error ?? saveLimit.error} />
      {workload.isLoading || !w || !status ? <Spinner /> : (
        <div className="flex flex-col gap-6">
          <section aria-label="This week" className={cn('relative overflow-hidden rounded-3xl p-6 text-white shadow-glow sm:p-8', status.box)}>
            <div className="pointer-events-none absolute -right-16 -top-20 h-64 w-64 rounded-full bg-white/10 blur-2xl" aria-hidden />
            <div className="relative">
              <p className="flex items-center gap-2 text-sm font-medium text-white/90"><status.icon className="h-4 w-4" aria-hidden />{status.label}</p>
              <p className="mt-1 text-4xl font-extrabold tracking-tight sm:text-5xl">{hoursText(w.totalMinutes)}<span className="ml-2 text-lg font-semibold text-white/90">of your {w.limitHours} h limit</span></p>
              <p role={w.overloaded ? 'alert' : undefined} className="mt-2 max-w-2xl font-medium text-white/95">
                {w.overloaded
                  ? <>{hoursText(w.totalMinutes)} planned against your limit of {w.limitHours} h. That is {hoursText(-left)} too much: move a study session or a personal plan to a calmer week.</>
                  : w.percent >= 85 ? <>Only {hoursText(left)} left this week. Think twice before adding more.</>
                    : <>{hoursText(left)} free before you reach your limit. A good week to get ahead.</>}
                {busiest && busiest.totalMinutes > 0 && <> Busiest day: {DAY_NAMES[busiestIndex]} with {hoursText(busiest.totalMinutes)}.</>}
              </p>
              <div className="mt-5">
                <div className="relative flex h-5 overflow-hidden rounded-full bg-white/15" role="img" aria-label={`${w.percent}% of your weekly limit`}>
                  {CATEGORIES.map((k) => (w.categories[k] ?? 0) > 0 && (
                    <div key={k} style={{ width: `${((w.categories[k] ?? 0) / scale) * 100}%`, background: cc[k] }} className="h-full border-r border-white/40 last:border-r-0" />
                  ))}
                  <span className="absolute inset-y-0 w-0.5 bg-white" style={{ left: `${((w.limitHours * 60) / scale) * 100}%` }} aria-hidden />
                </div>
                <p className="mt-1 text-right text-[11px] text-white/90">White line = your limit</p>
              </div>
              <ul className="mt-3 grid grid-cols-2 gap-3 sm:grid-cols-4">
                {CATEGORIES.map((k) => (
                  <li key={k} className="rounded-2xl bg-black/15 px-3 py-2 ring-1 ring-white/15">
                    <span className="flex items-center gap-1.5 text-xs text-white/90"><span className="h-2.5 w-2.5 rounded-full" style={{ background: cc[k] }} aria-hidden />{CATEGORY_LABEL[k]}</span>
                    <span className="block text-xl font-extrabold">{hoursText(w.categories[k] ?? 0)}</span>
                  </li>
                ))}
              </ul>
              <div className="mt-4">
                {!editing ? (
                  <Button variant="secondary" size="sm" icon={<Pencil className="h-4 w-4" />} onClick={() => setEditing(true)}>Change limit</Button>
                ) : (
                  <form className="flex flex-wrap items-end gap-3 rounded-2xl bg-white/95 p-3 text-fg" onSubmit={(e) => { e.preventDefault(); if (!limitBad && limit) saveLimit.mutate(); }}>
                    <Input label="Weekly limit (hours)" type="number" min="5" max="120" autoFocus placeholder={String(w.limitHours)} value={limit} onChange={(e) => setLimit(e.target.value)} error={limitBad ? '5 - 120 hours' : undefined} />
                    <Button type="submit" disabled={!limit || limitBad} loading={saveLimit.isPending}>Save limit</Button>
                    <Button variant="ghost" onClick={() => { setEditing(false); setLimit(''); }}>Cancel</Button>
                  </form>
                )}
              </div>
            </div>
          </section>
          <ChartCard title="Hours per day" subtitle="Which days are the fullest, by area">
            <BarChart data={w.days.map((d, i) => ({ day: DAY_NAMES[i], ...Object.fromEntries(CATEGORIES.map((k) => [CATEGORY_LABEL[k], h(d.minutes[k] ?? 0)])) }))}>
              <CartesianGrid strokeDasharray="3 3" stroke={c.grid} vertical={false} />
              <XAxis dataKey="day" stroke={c.muted} fontSize={12} />
              <YAxis stroke={c.muted} fontSize={12} unit="h" />
              <Tooltip />
              <Legend />
              {CATEGORIES.map((k, i) => <Bar key={k} dataKey={CATEGORY_LABEL[k]} stackId="a" fill={cc[k]} stroke={c.surface} strokeWidth={1} radius={i === CATEGORIES.length - 1 ? [6, 6, 0, 0] : undefined} />)}
            </BarChart>
          </ChartCard>
          {w.history.length > 0 && (
            <ChartCard title="Last weeks" subtitle={`Dashed line: your ${w.limitHours} h limit`}>
              <BarChart data={w.history.map((x) => ({ week: formatDate(x.weekStart, { day: 'numeric', month: 'short' }), ...Object.fromEntries(CATEGORIES.map((k) => [CATEGORY_LABEL[k], h(x.categories[k] ?? 0)])) }))}>
                <CartesianGrid strokeDasharray="3 3" stroke={c.grid} vertical={false} />
                <XAxis dataKey="week" stroke={c.muted} fontSize={12} />
                <YAxis stroke={c.muted} fontSize={12} unit="h" />
                <Tooltip />
                <Legend />
                <ReferenceLine y={w.limitHours} stroke={c.danger} strokeDasharray="6 4" />
                {CATEGORIES.map((k, i) => <Bar key={k} dataKey={CATEGORY_LABEL[k]} stackId="a" fill={cc[k]} stroke={c.surface} strokeWidth={1} radius={i === CATEGORIES.length - 1 ? [6, 6, 0, 0] : undefined} />)}
              </BarChart>
            </ChartCard>
          )}
        </div>
      )}
    </div>
  );
}
