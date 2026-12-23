import { CartesianGrid, Legend, Line, LineChart, Tooltip, XAxis, YAxis } from 'recharts';
import { ChartCard, EmptyState } from '@/components/ui';
import { LineChart as LineIcon } from 'lucide-react';
import { chartColors } from '@/lib/chartColors';
import { formatDate } from '@/lib/format';
import { DIMENSIONS, ORDER, type HistoryPoint } from '../api';

/** E26-03 the weekly history: the overall score and each dimension. */
export function HistoryChart({ history }: { history: HistoryPoint[] }) {
  const c = chartColors();
  if (history.length < 2) {
    return (
      <div className="card p-5">
        <EmptyState icon={<LineIcon className="h-6 w-6" />} title="Your history starts soon"
          description="Every Monday DayOra stores last week's score. After two weeks you will see your trend here." />
      </div>
    );
  }
  const data = history.map((h) => ({ ...h, label: formatDate(h.weekStart, { day: 'numeric', month: 'short' }) }));
  return (
    <ChartCard title="Week by week" subtitle="Overall score with your current weights, and each dimension" height={300}>
      <LineChart data={data} margin={{ left: -18, right: 8 }}>
        <CartesianGrid vertical={false} stroke={c.grid} />
        <XAxis dataKey="label" tick={{ fontSize: 11, fill: c.muted }} />
        <YAxis domain={[0, 100]} tick={{ fontSize: 11, fill: c.muted }} />
        <Tooltip formatter={(v: number) => `${v}/100`} />
        <Legend wrapperStyle={{ fontSize: 12 }} />
        <Line dataKey="score" name="Overall" stroke={c.brand} strokeWidth={3.5} dot={{ r: 3.5 }} connectNulls />
        {ORDER.map((d) => (
          <Line key={d} dataKey={DIMENSIONS[d].key} name={DIMENSIONS[d].label} stroke={DIMENSIONS[d].color}
            strokeWidth={1.5} strokeOpacity={0.8} dot={false} connectNulls />
        ))}
      </LineChart>
    </ChartCard>
  );
}
