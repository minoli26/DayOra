import { Bar, CartesianGrid, Cell, ComposedChart, Legend, Line, Tooltip, XAxis, YAxis } from 'recharts';
import { ChartCard } from '@/components/ui';
import { chartColors } from '@/lib/chartColors';
import { formatDate, formatLKR } from '@/lib/format';
import type { WeekPoint } from '../api';

const compact = (v: number) => (v >= 1000 ? `${Math.round(v / 100) / 10}k` : String(v));

/** E25-05 busyness (bars, right axis) against spending (line, left axis) by week; coming weeks predicted. */
export function WeeklyChart({ weeks }: { weeks: WeekPoint[] }) {
  const c = chartColors();
  const data = weeks.map((w) => ({ ...w, label: formatDate(w.weekStart, { day: 'numeric', month: 'short' }) }));
  return (
    <ChartCard title="Busy weeks and what you spent" subtitle="Bars: how busy each week was (red = very busy). Red line: money spent. Dashed line: what DayOra expects." height={300}>
      <ComposedChart data={data} margin={{ left: -6, right: 4 }}>
        <CartesianGrid vertical={false} stroke={c.grid} />
        <XAxis dataKey="label" tick={{ fontSize: 11, fill: c.muted }} />
        <YAxis yAxisId="rs" tickFormatter={compact} tick={{ fontSize: 11, fill: c.muted }} />
        <YAxis yAxisId="busy" orientation="right" domain={[0, 100]} tick={{ fontSize: 11, fill: c.muted }} />
        <Tooltip formatter={(v: number, name: string) => (name === 'Busyness' ? `${v}/100` : formatLKR(v))} />
        <Legend wrapperStyle={{ fontSize: 12 }} />
        <Bar yAxisId="busy" dataKey="busyness" name="Busyness" radius={[4, 4, 0, 0]} barSize={18}>
          {data.map((w) => <Cell key={w.weekStart} fill={w.heavy ? c.danger : w.future ? c.warning : c.brand} fillOpacity={w.future ? 0.55 : 0.35} />)}
        </Bar>
        <Line yAxisId="rs" dataKey="spending" name="Spent" stroke={c.danger} strokeWidth={2.5} dot={{ r: 3 }} connectNulls={false} />
        <Line yAxisId="rs" dataKey="predicted" name="Expected" stroke={c.muted} strokeDasharray="5 4" strokeWidth={1.5} dot={false} />
      </ComposedChart>
    </ChartCard>
  );
}
