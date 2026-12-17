import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Bar, BarChart, CartesianGrid, Legend, Tooltip, XAxis, YAxis } from 'recharts';
import { ChartCard, ErrorBanner, Segmented, Spinner } from '@/components/ui';
import { chartColors } from '@/lib/chartColors';
import { cn } from '@/lib/cn';
import { hoursText, workTimeApi, type EstimateRow } from '../api';

const hours = (m: number | null) => (m == null ? 0 : Math.round((m / 60) * 10) / 10);

function VarianceTable({ rows }: { rows: EstimateRow[] }) {
  return (
    <table className="w-full text-sm">
      <caption className="sr-only">Estimated and actual time</caption>
      <thead><tr className="text-left text-xs text-muted"><th className="py-1 font-medium">Item</th><th className="font-medium">Estimate</th><th className="font-medium">Actual</th><th className="font-medium">Difference</th></tr></thead>
      <tbody>
        {rows.map((r) => (
          <tr key={r.id ?? r.title} className="border-t border-border">
            <td className="py-1.5">{r.title}</td>
            <td className="tabular-nums">{r.estimateMinutes != null ? hoursText(r.estimateMinutes) : '-'}</td>
            <td className="tabular-nums">{hoursText(r.actualMinutes)}</td>
            <td className={cn('tabular-nums', r.variancePercent != null && r.variancePercent > 20 && 'font-medium text-danger', r.variancePercent != null && r.variancePercent < -20 && 'text-success')}>
              {r.variancePercent == null ? 'No estimate' : `${r.variancePercent > 0 ? '+' : ''}${r.variancePercent}%`}
            </td>
          </tr>
        ))}
      </tbody>
    </table>
  );
}

/** Estimated vs actual time per task and per project (E16-04). */
export function EstimateReport({ from, to }: { from: string; to: string }) {
  const [by, setBy] = useState<'tasks' | 'projects'>('tasks');
  const report = useQuery({ queryKey: ['work-time', 'report', from, to], queryFn: () => workTimeApi.report(from, to) });
  if (report.isLoading) return <Spinner />;
  if (!report.data) return <ErrorBanner error={report.error} />;
  const rows = report.data[by];
  const c = chartColors();
  const data = rows.slice(0, 10).map((r) => ({ name: r.title.length > 22 ? `${r.title.slice(0, 21)}…` : r.title, Estimate: hours(r.estimateMinutes), Actual: hours(r.actualMinutes) }));
  return (
    <div className="flex flex-col gap-4">
      <Segmented label="Group by" value={by} onChange={setBy} options={[{ value: 'tasks', label: 'By task' }, { value: 'projects', label: 'By project' }]} />
      {rows.length === 0 ? <p className="text-sm text-muted">No time logged in this period.</p> : (
        <>
          <ChartCard title="Estimated vs actual hours" subtitle={`${hoursText(report.data.totalMinutes)} logged`} height={Math.max(200, data.length * 44)}>
            <BarChart data={data} layout="vertical" margin={{ left: 8 }}>
              <CartesianGrid strokeDasharray="3 3" stroke={c.grid} horizontal={false} />
              <XAxis type="number" stroke={c.muted} fontSize={12} unit="h" />
              <YAxis type="category" dataKey="name" stroke={c.muted} fontSize={12} width={150} />
              <Tooltip />
              <Legend />
              <Bar dataKey="Estimate" fill={c.muted} radius={[0, 6, 6, 0]} />
              <Bar dataKey="Actual" fill={c.brand} radius={[0, 6, 6, 0]} />
            </BarChart>
          </ChartCard>
          <VarianceTable rows={rows} />
        </>
      )}
    </div>
  );
}
