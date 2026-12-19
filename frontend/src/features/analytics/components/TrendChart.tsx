import { Bar, BarChart, CartesianGrid, ReferenceLine, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import type { SlotProps } from '@/app/registry';
import { chartColors } from '@/lib/chartColors';
import { formatDate, formatLKR } from '@/lib/format';
import { useInsight } from '../useInsight';

interface Week {
  from: string;
  amount: number;
}

const short = (iso: string) => formatDate(iso, { day: 'numeric', month: 'short' });

/** Weekly totals behind a rising trend, with the suggested budget as a line (E23-02). */
export function TrendChart({ moduleId }: SlotProps) {
  const insight = useInsight(moduleId);
  const weeks = (insight?.snapshot.weeks as Week[] | undefined) ?? [];
  if (weeks.length === 0) return null;
  const budget = Number(insight?.snapshot.suggestedBudget);
  const c = chartColors();
  return (
    <figure className="mt-3">
      <div className="h-44" aria-hidden>
        <ResponsiveContainer width="100%" height="100%">
          <BarChart data={weeks} margin={{ top: 8, right: 8, bottom: 0, left: 0 }}>
            <CartesianGrid vertical={false} stroke={c.grid} />
            <XAxis dataKey="from" tickFormatter={short} tick={{ fill: c.muted, fontSize: 11 }} tickLine={false} axisLine={{ stroke: c.grid }} />
            <YAxis tick={{ fill: c.muted, fontSize: 11 }} tickLine={false} axisLine={false} width={48} />
            <Tooltip cursor={{ fill: c.grid, opacity: 0.4 }} formatter={(v) => [formatLKR(Number(v)), 'Spent']} labelFormatter={(d) => `Week from ${short(String(d))}`} />
            <Bar dataKey="amount" fill={c.brand} radius={[4, 4, 0, 0]} maxBarSize={28} isAnimationActive={false} />
            <ReferenceLine y={budget} stroke={c.muted} strokeDasharray="5 4" />
          </BarChart>
        </ResponsiveContainer>
      </div>
      <figcaption className="text-xs text-muted">Spending per week. Dashed line: suggested budget of {formatLKR(budget)}.</figcaption>
      <ul className="sr-only">
        {weeks.map((w) => <li key={w.from}>Week from {short(w.from)}: {formatLKR(w.amount)}</li>)}
      </ul>
    </figure>
  );
}
