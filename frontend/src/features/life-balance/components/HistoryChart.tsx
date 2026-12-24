import { useState } from 'react';
import { CartesianGrid, Line, LineChart, Tooltip, XAxis, YAxis } from 'recharts';
import { ChartCard, EmptyState } from '@/components/ui';
import { LineChart as LineIcon } from 'lucide-react';
import { chartColors } from '@/lib/chartColors';
import { formatDate } from '@/lib/format';
import { cn } from '@/lib/cn';
import { DIMENSIONS, ORDER, type Dimension, type HistoryPoint } from '../api';

/**
 * E26-03 the weekly history. The overall score is always drawn; one area at a time can be laid
 * next to it, so the chart never turns into five crossing lines.
 */
export function HistoryChart({ history }: { history: HistoryPoint[] }) {
  const c = chartColors();
  const [area, setArea] = useState<Dimension | null>(null);
  if (history.length < 2) {
    return (
      <div className="card p-5">
        <EmptyState icon={<LineIcon className="h-6 w-6" />} title="Your history starts soon"
          description="Every Monday DayOra stores last week's score. After two weeks you will see your trend here." />
      </div>
    );
  }
  const data = history.map((h) => ({ ...h, label: formatDate(h.weekStart, { day: 'numeric', month: 'short' }) }));
  const picked = area ? DIMENSIONS[area] : null;
  return (
    <ChartCard title="Week by week"
      subtitle={picked ? `Your overall score (thick line) next to ${picked.label.toLowerCase()}` : 'Your overall score each week. Pick an area to compare it.'}
      height={260}
      footer={(
        <div className="flex flex-wrap gap-1.5" role="group" aria-label="Compare with an area">
          <button type="button" aria-pressed={area === null} onClick={() => setArea(null)}
            className={cn('rounded-full px-3 py-1 text-xs font-medium ring-1 transition', area === null ? 'bg-brand text-brand-fg ring-brand' : 'text-muted ring-border hover:text-fg')}>
            Overall only
          </button>
          {ORDER.map((d) => (
            <button key={d} type="button" aria-pressed={area === d} onClick={() => setArea(area === d ? null : d)}
              className={cn('flex items-center gap-1.5 rounded-full px-3 py-1 text-xs font-medium ring-1 transition', area === d ? 'text-fg ring-2' : 'text-muted ring-border hover:text-fg')}
              style={area === d ? { boxShadow: `inset 0 0 0 2px ${DIMENSIONS[d].color}` } : undefined}>
              <span className="h-2 w-2 rounded-full" style={{ backgroundColor: DIMENSIONS[d].color }} />
              {DIMENSIONS[d].label}
            </button>
          ))}
        </div>
      )}>
      <LineChart data={data} margin={{ left: -18, right: 8 }}>
        <CartesianGrid vertical={false} stroke={c.grid} />
        <XAxis dataKey="label" tick={{ fontSize: 11, fill: c.muted }} />
        <YAxis domain={[0, 100]} tick={{ fontSize: 11, fill: c.muted }} />
        <Tooltip formatter={(v: number) => `${v}/100`} />
        <Line dataKey="score" name="Overall" stroke={c.brand} strokeWidth={3.5} dot={{ r: 3.5 }} connectNulls />
        {picked && (
          <Line dataKey={picked.key} name={picked.label} stroke={picked.color} strokeWidth={2} strokeDasharray="5 4" dot={false} connectNulls />
        )}
      </LineChart>
    </ChartCard>
  );
}
