import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Bar, BarChart, CartesianGrid, Legend, ReferenceLine, Tooltip, XAxis, YAxis } from 'recharts';
import { AlertTriangle, ChevronLeft, ChevronRight } from 'lucide-react';
import { Button, Card, ChartCard, ErrorBanner, Input, PageHeader, ProgressBar, Spinner, StatCard } from '@/components/ui';
import { chartColors } from '@/lib/chartColors';
import { formatDate, isoDate } from '@/lib/format';
import { CATEGORIES, CATEGORY_LABEL, DAY_NAMES, addDays, categoryColors, hoursText, mondayOf, workTimeApi } from '../api';

const h = (m: number) => Math.round((m / 60) * 10) / 10;

/** E16-05: classes, study, work and personal time for one week against a weekly limit. */
export function WorkloadPage() {
  const qc = useQueryClient();
  const [monday, setMonday] = useState(() => mondayOf(new Date()));
  const weekStart = isoDate(monday);
  const workload = useQuery({ queryKey: ['work-time', 'workload', weekStart], queryFn: () => workTimeApi.workload(weekStart) });
  const [limit, setLimit] = useState('');
  const saveLimit = useMutation({ mutationFn: () => workTimeApi.setLimit(Number(limit)), onSuccess: () => { setLimit(''); qc.invalidateQueries({ queryKey: ['work-time', 'workload'] }); } });
  const w = workload.data;
  const c = chartColors();
  const cc = categoryColors();
  const limitBad = limit !== '' && !(Number(limit) >= 5 && Number(limit) <= 120);

  return (
    <div>
      <PageHeader title="Workload" description="Everything that takes your time in one place, so you can spot an overloaded week early." />
      <div className="mb-4 flex items-center gap-2">
        <Button variant="ghost" size="icon" aria-label="Previous week" onClick={() => setMonday(addDays(monday, -7))}><ChevronLeft className="h-4 w-4" /></Button>
        <span className="font-medium">Week of {formatDate(monday, { day: 'numeric', month: 'short', year: 'numeric' })}</span>
        <Button variant="ghost" size="icon" aria-label="Next week" onClick={() => setMonday(addDays(monday, 7))}><ChevronRight className="h-4 w-4" /></Button>
      </div>
      <ErrorBanner error={workload.error ?? saveLimit.error} />
      {workload.isLoading || !w ? <Spinner /> : (
        <div className="flex flex-col gap-6">
          {w.overloaded && (
            <div role="alert" className="flex items-start gap-3 rounded-2xl border border-danger/30 bg-danger/5 p-4 text-sm">
              <AlertTriangle className="mt-0.5 h-5 w-5 shrink-0 text-danger" aria-hidden />
              <p><span className="font-semibold text-danger">Overloaded week.</span> {hoursText(w.totalMinutes)} planned against your limit of {w.limitHours} h. Move or drop something flexible.</p>
            </div>
          )}
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-5">
            <StatCard label="Total this week" value={hoursText(w.totalMinutes)} hint={`${w.percent}% of ${w.limitHours} h`} tone={w.overloaded ? 'danger' : w.percent >= 85 ? 'warning' : 'success'} />
            {CATEGORIES.map((k) => <StatCard key={k} label={CATEGORY_LABEL[k]} value={hoursText(w.categories[k] ?? 0)} />)}
          </div>
          <Card className="p-5">
            <ProgressBar value={Math.min(100, w.percent)} tone={w.overloaded ? 'danger' : w.percent >= 85 ? 'warning' : 'brand'} label="Share of weekly limit" />
            <form className="mt-4 flex flex-wrap items-end gap-3" onSubmit={(e) => { e.preventDefault(); if (!limitBad && limit) saveLimit.mutate(); }}>
              <Input label="Weekly limit (hours)" type="number" min="5" max="120" placeholder={String(w.limitHours)} value={limit} onChange={(e) => setLimit(e.target.value)} error={limitBad ? '5 - 120 hours' : undefined} />
              <Button type="submit" variant="secondary" disabled={!limit || limitBad} loading={saveLimit.isPending}>Save limit</Button>
            </form>
          </Card>
          <ChartCard title="Hours per day">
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
