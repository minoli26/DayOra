import { useQuery } from '@tanstack/react-query';
import { CalendarClock, Gauge, LineChart, TriangleAlert } from 'lucide-react';
import { ErrorBanner, PageHeader, Spinner } from '@/components/ui';
import { formatLKR } from '@/lib/format';
import { cashFlowApi } from '../api';
import { BalanceChart } from '../components/BalanceChart';
import { Breakdown } from '../components/Breakdown';
import { LimitHero } from '../components/LimitHero';
import { SettingsForm } from '../components/SettingsForm';
import { shortDate, shortageAdvice } from '../utils';

const GUIDE = [
  { icon: Gauge, title: 'One number for today', text: 'Stay under the daily amount and every bill, goal and your safety buffer are covered.' },
  { icon: CalendarClock, title: 'Until your next income', text: 'The money you have is shared over the days until you are paid again.' },
  { icon: LineChart, title: 'See trouble early', text: 'The chart shows where your balance is going, so you can react before it runs out.' },
];

/** E22 Safe-to-spend limit, cash-flow projection and their settings. */
export function SafeToSpendPage() {
  const { data, error, isLoading } = useQuery({ queryKey: ['safe-to-spend', 'overview'], queryFn: cashFlowApi.overview });
  const s = data?.safeToSpend;
  return (
    <div className="flex flex-col gap-5">
      <PageHeader title="Safe to spend" description="What you can spend each day and still pay every bill." guide={GUIDE} />
      <ErrorBanner error={error} />
      {isLoading && <Spinner />}
      {data && s && (
        <>
          <LimitHero s={s} />
          {data.shortage && (
            <div role="alert" className="flex items-start gap-3 rounded-2xl border border-danger/40 bg-danger/5 p-4">
              <TriangleAlert className="mt-0.5 h-5 w-5 shrink-0 text-danger" aria-hidden />
              <div>
                <p className="font-semibold">You will be {formatLKR(data.shortage.shortBy, { whole: true })} short on {shortDate(data.shortage.date)}</p>
                <p className="text-sm text-muted">{shortageAdvice(data)}</p>
              </div>
            </div>
          )}
          <div className="grid items-start gap-5 lg:grid-cols-2">
            <Breakdown s={s} />
            <SettingsForm />
          </div>
          <BalanceChart data={data} />
        </>
      )}
    </div>
  );
}
