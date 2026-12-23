import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useMutation, useQuery } from '@tanstack/react-query';
import {
  Bar, BarChart, CartesianGrid, Cell, Legend, Pie, PieChart, ReferenceLine, Tooltip, XAxis, YAxis,
} from 'recharts';
import { FileDown, FileSpreadsheet, TrendingDown, TrendingUp } from 'lucide-react';
import { Badge, Button, Card, CardHeader, ChartCard, EmptyState, ErrorBanner, Input, PageHeader, Select, Spinner } from '@/components/ui';
import { chartColors } from '@/lib/chartColors';
import { formatDate, formatLKR, formatPercent } from '@/lib/format';
import { useCategories } from '@/features/transactions/hooks';
import { CategorySelect } from '@/features/transactions/components/CategorySelect';
import { reportApi } from '../api';
import { HeatmapGrid } from '../components/HeatmapGrid';
import { compactRs, granularityFor, periodRange, type PeriodKey } from '../utils';

/** E07-01 .. E07-06 reports & analytics. */
export function ReportsPage() {
  const [period, setPeriod] = useState<PeriodKey>('this-month');
  const [custom, setCustom] = useState(() => periodRange('this-month'));
  const range = periodRange(period, new Date(), custom);
  const exportPdf = useMutation({ mutationFn: () => reportApi.exportPdf(range.from, range.to) });
  const exportCsv = useMutation({ mutationFn: () => reportApi.exportCsv({ from: range.from, to: range.to }) });

  return (
    <div>
      <PageHeader title="Reports" description={`${formatDate(range.from)} - ${formatDate(range.to)}`}
                  actions={<>
                    <Button variant="secondary" icon={<FileSpreadsheet className="h-4 w-4" />} onClick={() => exportCsv.mutate()} loading={exportCsv.isPending}>CSV</Button>
                    <Button icon={<FileDown className="h-4 w-4" />} onClick={() => exportPdf.mutate()} loading={exportPdf.isPending}>PDF report</Button>
                  </>} />
      <ErrorBanner error={exportPdf.error ?? exportCsv.error} />
      <div className="mb-4 flex flex-wrap items-end gap-3">
        <div className="w-48">
          <Select label="Period" value={period} onChange={(e) => setPeriod(e.target.value as PeriodKey)}>
            <option value="this-month">This month</option>
            <option value="last-month">Last month</option>
            <option value="last-3-months">Last 3 months</option>
            <option value="last-6-months">Last 6 months</option>
            <option value="custom">Custom</option>
          </Select>
        </div>
        {period === 'custom' && (
          <>
            <Input label="From" type="date" value={custom.from} onChange={(e) => setCustom({ ...custom, from: e.target.value })} />
            <Input label="To" type="date" value={custom.to} onChange={(e) => setCustom({ ...custom, to: e.target.value })} />
          </>
        )}
      </div>

      <div className="grid gap-4 lg:grid-cols-2">
        <CategoryDonut from={range.from} to={range.to} />
        <TrendChart from={range.from} to={range.to} />
        <MonthComparisonCard />
        <CashflowChart />
        <div className="lg:col-span-2"><HeatmapCard from={range.from} to={range.to} /></div>
      </div>
    </div>
  );
}

function CategoryDonut({ from, to }: { from: string; to: string }) {
  const navigate = useNavigate();
  const { data, isLoading } = useQuery({ queryKey: ['reports', 'cat', from, to], queryFn: () => reportApi.byCategory(from, to) });
  if (isLoading) return <Card><Spinner /></Card>;
  if (!data || data.slices.length === 0) return <Card><CardHeader title="Spending by category" /><EmptyState title="No expenses in this period" /></Card>;
  const open = (categoryId: string) => navigate(`/transactions?categoryId=${categoryId}&from=${from}&to=${to}&type=EXPENSE`);
  return (
    <ChartCard title="Spending by category" subtitle={`Total ${formatLKR(data.total, { whole: true })} - click a slice to see its transactions`}
               footer={
                 <ul className="grid grid-cols-2 gap-x-4 gap-y-1 text-sm">
                   {data.slices.slice(0, 8).map((s) => (
                     <li key={s.categoryId}>
                       <button type="button" onClick={() => open(s.categoryId)} className="flex w-full items-center gap-2 text-left hover:text-brand">
                         <span className="h-2.5 w-2.5 shrink-0 rounded-full" style={{ backgroundColor: s.color }} />
                         <span className="flex-1 truncate">{s.name}</span>
                         <span className="text-muted">{formatPercent(s.percent)}</span>
                       </button>
                     </li>
                   ))}
                 </ul>
               }>
      <PieChart>
        <Pie data={data.slices} dataKey="amount" nameKey="name" innerRadius="55%" outerRadius="85%" paddingAngle={2}
             onClick={(d: { categoryId?: string }) => d.categoryId && open(d.categoryId)} cursor="pointer">
          {data.slices.map((s) => <Cell key={s.categoryId} fill={s.color} stroke="none" />)}
        </Pie>
        <Tooltip formatter={(v: number) => formatLKR(v)} />
      </PieChart>
    </ChartCard>
  );
}

function TrendChart({ from, to }: { from: string; to: string }) {
  const granularity = granularityFor(from, to);
  const { data } = useQuery({ queryKey: ['reports', 'trend', from, to, granularity], queryFn: () => reportApi.trend(from, to, granularity) });
  const c = chartColors();
  return (
    <ChartCard title={granularity === 'DAY' ? 'Daily spending' : 'Monthly spending'}
               subtitle={data ? `Average ${formatLKR(data.average, { whole: true })} per ${granularity === 'DAY' ? 'day' : 'month'}` : undefined}>
      <BarChart data={data?.points ?? []} margin={{ left: -10, right: 8 }}>
        <CartesianGrid vertical={false} stroke={c.grid} />
        <XAxis dataKey="label" tick={{ fontSize: 11, fill: c.muted }} interval="preserveStartEnd" />
        <YAxis tickFormatter={compactRs} tick={{ fontSize: 11, fill: c.muted }} />
        <Tooltip formatter={(v: number) => formatLKR(v)} />
        <Bar dataKey="amount" name="Spent" fill={c.brand} radius={[4, 4, 0, 0]} />
        {data?.budgetLine != null && (
          <ReferenceLine y={data.budgetLine} stroke={c.danger} strokeDasharray="4 4"
                         label={{ value: 'Budget', position: 'insideTopRight', fill: c.danger, fontSize: 11 }} />
        )}
      </BarChart>
    </ChartCard>
  );
}

function MonthComparisonCard() {
  const now = new Date();
  const month = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}`;
  const { data, isLoading } = useQuery({ queryKey: ['reports', 'cmp', month], queryFn: () => reportApi.monthComparison(month) });
  if (isLoading || !data) return <Card><Spinner /></Card>;
  const up = data.change > 0;
  return (
    <Card>
      <CardHeader title="This month vs last month"
                  subtitle={`${formatLKR(data.totalThisMonth, { whole: true })} vs ${formatLKR(data.totalLastMonth, { whole: true })}`}
                  action={data.changePercent != null && (
                    <Badge tone={up ? 'danger' : 'success'}>
                      {up ? <TrendingUp className="h-3 w-3" /> : <TrendingDown className="h-3 w-3" />}{up ? '+' : ''}{formatPercent(data.changePercent)}
                    </Badge>
                  )} />
      {data.categories.length === 0 ? <p className="text-sm text-muted">No spending in these months yet.</p> : (
        <div className="overflow-x-auto"><table className="w-full text-sm">
          <thead>
            <tr className="text-left text-xs text-muted">
              <th className="pb-2 font-medium">Category</th>
              <th className="pb-2 text-right font-medium">This</th>
              <th className="pb-2 text-right font-medium">Last</th>
              <th className="pb-2 text-right font-medium">Change</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-border">
            {data.categories.slice(0, 8).map((r) => (
              <tr key={r.categoryId}>
                <td className="py-2"><span className="mr-2 inline-block h-2.5 w-2.5 rounded-full" style={{ backgroundColor: r.color }} />{r.name}</td>
                <td className="py-2 text-right">{formatLKR(r.thisMonth, { whole: true })}</td>
                <td className="py-2 text-right text-muted">{formatLKR(r.lastMonth, { whole: true })}</td>
                <td className={`py-2 text-right font-medium ${r.change > 0 ? 'text-danger' : r.change < 0 ? 'text-success' : 'text-muted'}`}>
                  {r.change > 0 ? '+' : ''}{formatLKR(r.change, { whole: true })}
                  {r.changePercent != null && <span className="block text-xs font-normal">{r.change > 0 ? '+' : ''}{formatPercent(r.changePercent)}</span>}
                </td>
              </tr>
            ))}
          </tbody>
        </table></div>
      )}
    </Card>
  );
}

function CashflowChart() {
  const { data } = useQuery({ queryKey: ['reports', 'cash', 6], queryFn: () => reportApi.cashflow(6) });
  const c = chartColors();
  const months = (data?.months ?? []).map((m) => ({ ...m, label: monthLabel(m.month) }));
  const rate = data?.averageSavingsRate;
  const subtitle = rate == null ? 'Money in and money out, month by month'
    : rate >= 0 ? `Money in (green) and out (red). On average you kept ${formatPercent(rate, 0)} of what came in.`
      : `Money in (green) and out (red). On average you spent ${formatPercent(-rate, 0)} more than came in.`;
  return (
    <ChartCard title="Income vs expenses" subtitle={subtitle}>
      <BarChart data={months} margin={{ left: -10, right: 0 }}>
        <CartesianGrid vertical={false} stroke={c.grid} />
        <XAxis dataKey="label" tick={{ fontSize: 11, fill: c.muted }} />
        <YAxis tickFormatter={compactRs} tick={{ fontSize: 11, fill: c.muted }} />
        <Tooltip formatter={(v: number) => formatLKR(v)} />
        <Legend wrapperStyle={{ fontSize: 12 }} />
        <Bar dataKey="income" name="Income" fill={c.success} radius={[4, 4, 0, 0]} />
        <Bar dataKey="expense" name="Expenses" fill={c.danger} radius={[4, 4, 0, 0]} />
      </BarChart>
    </ChartCard>
  );
}

/** "2026-08" becomes "Aug 26". */
function monthLabel(month: string) {
  const [y, m] = month.split('-').map(Number);
  if (!y || !m) return month;
  return new Date(y, m - 1, 1).toLocaleDateString('en-GB', { month: 'short', year: '2-digit' });
}

function HeatmapCard({ from, to }: { from: string; to: string }) {
  const [categoryId, setCategoryId] = useState('');
  const { data: tree = [] } = useCategories();
  const { data, isLoading } = useQuery({
    queryKey: ['reports', 'heat', from, to, categoryId],
    queryFn: () => reportApi.heatmap(from, to, categoryId || undefined),
  });
  return (
    <Card>
      <CardHeader title="When do you spend?" subtitle={data?.busiestSlot ? `Busiest time: ${data.busiestSlot}` : 'Spending by day of week and time of day'}
                  action={<div className="w-56"><CategorySelect allowAll tree={tree} label="" value={categoryId} onChange={setCategoryId} /></div>} />
      {isLoading || !data ? <Spinner /> : <HeatmapGrid data={data} />}
    </Card>
  );
}
