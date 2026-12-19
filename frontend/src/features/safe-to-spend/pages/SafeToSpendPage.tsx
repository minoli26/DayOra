import { useQuery } from '@tanstack/react-query';
import { TriangleAlert } from 'lucide-react';
import { Card, ErrorBanner, PageHeader, Spinner } from '@/components/ui';
import { formatLKR } from '@/lib/format';
import { cashFlowApi } from '../api';
import { BalanceChart } from '../components/BalanceChart';
import { Breakdown } from '../components/Breakdown';
import { SettingsForm } from '../components/SettingsForm';
import { shortDate, untilIncome } from '../utils';

/** E22 Safe-to-spend limit, cash-flow projection and their settings. */
export function SafeToSpendPage() {
  const { data, error, isLoading } = useQuery({ queryKey: ['safe-to-spend', 'overview'], queryFn: cashFlowApi.overview });
  const s = data?.safeToSpend;
  return (
    <div className="flex flex-col gap-5">
      <PageHeader title="Safe to spend" description="What you can spend each day and still pay every bill" />
      <ErrorBanner error={error} />
      {isLoading && <Spinner />}
      {data && s && (
        <>
          <Card>
            <p className="text-sm text-muted">Daily limit</p>
            <p className="mt-1 text-4xl font-bold tracking-tight">{formatLKR(s.perDay)}</p>
            <p className="mt-1 text-sm text-muted">{untilIncome(s)}. {formatLKR(s.spentToday)} spent today.</p>
          </Card>
          {data.shortage && (
            <div role="alert" className="flex items-start gap-3 rounded-2xl border border-danger/40 bg-danger/5 p-4">
              <TriangleAlert className="mt-0.5 h-5 w-5 shrink-0 text-danger" aria-hidden />
              <div>
                <p className="font-semibold">You will be {formatLKR(data.shortage.shortBy)} short on {shortDate(data.shortage.date)}</p>
                <p className="text-sm text-muted">
                  {Number(data.shortage.dailyLimit) > 0
                    ? `Spend at most ${formatLKR(data.shortage.dailyLimit)} a day to avoid it.`
                    : 'Your bills alone cost more than you have. Move a bill or add money before that day.'}
                </p>
              </div>
            </div>
          )}
          <BalanceChart data={data} />
          <div className="grid items-start gap-5 lg:grid-cols-2">
            <Breakdown s={s} />
            <SettingsForm />
          </div>
        </>
      )}
    </div>
  );
}
