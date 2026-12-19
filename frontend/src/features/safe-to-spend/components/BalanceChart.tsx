import { CartesianGrid, Line, LineChart, ReferenceDot, ReferenceLine, Tooltip, XAxis, YAxis } from 'recharts';
import { ChartCard } from '@/components/ui';
import { chartColors } from '@/lib/chartColors';
import { formatLKR } from '@/lib/format';
import type { CashFlow } from '../api';
import { chartPoints, shortDate, type ChartPoint } from '../utils';

const axisMoney = (v: number) => (Math.abs(v) >= 1000 ? `${Math.round(v / 100) / 10}k` : String(v));

function DayTooltip({ active, payload }: { active?: boolean; payload?: { payload: ChartPoint }[] }) {
  const p = active ? payload?.[0]?.payload : undefined;
  if (!p) return null;
  return (
    <div className="card p-3 text-xs shadow-lg">
      <p className="font-semibold">{shortDate(p.date)}</p>
      <p>{p.actual !== undefined ? 'Balance' : 'Projected'}: {formatLKR(p.actual ?? p.projected)}</p>
      {p.bills.map((b, i) => <p key={i} className="text-muted">{b.name}: {formatLKR(b.amount)}</p>)}
    </div>
  );
}

/** Balance of the last two weeks, the projection until the next income and the bills in between (E22-05). */
export function BalanceChart({ data }: { data: CashFlow }) {
  const c = chartColors();
  const points = chartPoints(data);
  const today = data.actual[data.actual.length - 1]?.date;
  return (
    <ChartCard
      title="Where your balance is going"
      subtitle={`Based on your usual spending: ${formatLKR(data.forecast.weekday, { whole: true })} on weekdays, ${formatLKR(data.forecast.weekend, { whole: true })} on weekend days${data.forecast.source === 'DEFAULT' ? ' (typical values until you have 4 weeks of data)' : ''}`}
      footer={(
        <>
          <ul className="flex flex-wrap gap-x-5 gap-y-1 text-xs text-muted">
            <li className="flex items-center gap-2"><span className="w-5 border-t-2 border-brand" aria-hidden />Your balance</li>
            <li className="flex items-center gap-2"><span className="w-5 border-t-2 border-dashed border-brand" aria-hidden />What we expect</li>
            <li className="flex items-center gap-2"><span className="h-2.5 w-2.5 rounded-full bg-warning" aria-hidden />Bill due</li>
          </ul>
          <details className="mt-3 text-sm">
            <summary className="cursor-pointer text-muted">Show as table</summary>
            <div className="mt-2 max-h-64 overflow-auto">
              <table className="w-full text-left text-xs">
                <thead><tr><th className="py-1">Day</th><th>Balance</th><th>Bills</th></tr></thead>
                <tbody>
                  {points.map((p) => (
                    <tr key={p.date} className="border-t border-border">
                      <td className="py-1">{shortDate(p.date)}</td>
                      <td>{formatLKR(p.actual ?? p.projected)}{p.actual === undefined && ' (projected)'}</td>
                      <td>{p.bills.map((b) => `${b.name} ${formatLKR(b.amount)}`).join(', ')}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </details>
        </>
      )}
    >
      <LineChart data={points} margin={{ top: 16, right: 12, bottom: 0, left: 0 }}>
        <CartesianGrid vertical={false} stroke={c.grid} />
        <XAxis dataKey="date" tickFormatter={shortDate} tick={{ fill: c.muted, fontSize: 11 }} tickLine={false} axisLine={{ stroke: c.grid }} minTickGap={28} />
        <YAxis tickFormatter={axisMoney} tick={{ fill: c.muted, fontSize: 11 }} tickLine={false} axisLine={false} width={44} />
        <Tooltip content={<DayTooltip />} />
        <ReferenceLine y={0} stroke={c.muted} />
        {today && <ReferenceLine x={today} stroke={c.muted} strokeDasharray="2 3" label={{ value: 'Today', position: 'top', fill: c.muted, fontSize: 11 }} />}
        <Line dataKey="actual" stroke={c.brand} strokeWidth={2} dot={false} isAnimationActive={false} />
        <Line dataKey="projected" stroke={c.brand} strokeWidth={2} strokeDasharray="6 4" dot={false} isAnimationActive={false} />
        {points.filter((p) => p.bills.length > 0).map((p) => (
          <ReferenceDot key={p.date} x={p.date} y={p.projected ?? p.actual} r={5} fill={c.warning} stroke={c.surface} strokeWidth={2} />
        ))}
      </LineChart>
    </ChartCard>
  );
}
