import { useQuery } from '@tanstack/react-query';
import { Bar, BarChart, CartesianGrid, Legend, Tooltip, XAxis, YAxis } from 'recharts';
import { Flame, Gauge, Target, Timer } from 'lucide-react';
import { ChartCard, ErrorBanner, Spinner, StatCard } from '@/components/ui';
import { chartColors } from '@/lib/chartColors';
import { formatDate } from '@/lib/format';
import { minutesLabel, studySessionApi } from '../api';

const hours = (m: number) => Math.round((m / 60) * 10) / 10;

/** Planned vs actual study time per week and per module (E11-04). */
export function StudyStatsView() {
  const { data, isLoading, error } = useQuery({ queryKey: ['study-sessions', 'stats'], queryFn: () => studySessionApi.stats(8) });
  if (isLoading) return <Spinner />;
  if (!data) return <ErrorBanner error={error} />;
  const c = chartColors();
  const weeks = data.weeks.map((w) => ({ week: formatDate(w.weekStart, { day: 'numeric', month: 'short' }), Planned: hours(w.plannedMinutes), Actual: hours(w.actualMinutes) }));
  const modules = data.modules.map((m) => ({ module: m.module?.code ?? '?', Planned: hours(m.plannedMinutes), Actual: hours(m.actualMinutes) }));
  return (
    <div className="flex flex-col gap-6">
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <StatCard label="Studied (8 weeks)" value={minutesLabel(data.actualMinutes)} icon={<Timer className="h-5 w-5" />} hint={`${data.sessionsLogged} sessions - ${data.pomodoros} pomodoros`} />
        <StatCard label="Plan completed" value={`${data.completion}%`} icon={<Target className="h-5 w-5" />} hint={`of ${minutesLabel(data.plannedMinutes)} planned`}
                  tone={data.completion >= 80 ? 'success' : data.completion >= 50 ? 'warning' : 'danger'} />
        <StatCard label="Study streak" value={`${data.streakDays} day${data.streakDays === 1 ? '' : 's'}`} icon={<Flame className="h-5 w-5" />} />
        <StatCard label="Average focus" value={data.averageFocus != null ? `${data.averageFocus} / 5` : '-'} icon={<Gauge className="h-5 w-5" />} />
      </div>
      <ChartCard title="Planned vs actual hours per week">
        <BarChart data={weeks}>
          <CartesianGrid strokeDasharray="3 3" stroke={c.grid} vertical={false} />
          <XAxis dataKey="week" stroke={c.muted} fontSize={12} />
          <YAxis stroke={c.muted} fontSize={12} unit="h" />
          <Tooltip />
          <Legend />
          <Bar dataKey="Planned" fill={c.muted} radius={[6, 6, 0, 0]} />
          <Bar dataKey="Actual" fill={c.brand} radius={[6, 6, 0, 0]} />
        </BarChart>
      </ChartCard>
      {modules.length > 0 && (
        <ChartCard title="Planned vs actual hours per module">
          <BarChart data={modules} layout="vertical">
            <CartesianGrid strokeDasharray="3 3" stroke={c.grid} horizontal={false} />
            <XAxis type="number" stroke={c.muted} fontSize={12} unit="h" />
            <YAxis type="category" dataKey="module" stroke={c.muted} fontSize={12} width={70} />
            <Tooltip />
            <Legend />
            <Bar dataKey="Planned" fill={c.muted} radius={[0, 6, 6, 0]} />
            <Bar dataKey="Actual" fill={c.success} radius={[0, 6, 6, 0]} />
          </BarChart>
        </ChartCard>
      )}
    </div>
  );
}
