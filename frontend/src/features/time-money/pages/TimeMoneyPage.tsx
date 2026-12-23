import { useQuery } from '@tanstack/react-query';
import { Activity, ChevronDown, FlaskConical, PiggyBank, Wallet } from 'lucide-react';
import { ErrorBanner, PageHeader, Spinner } from '@/components/ui';
import { timeMoneyApi, timeMoneyKey } from '../api';
import { SummaryHero } from '../components/SummaryHero';
import { HeavyWeekBanner } from '../components/HeavyWeekBanner';
import { NextDays } from '../components/NextDays';
import { SpendingShifts } from '../components/SpendingShifts';
import { WeeklyChart } from '../components/WeeklyChart';
import { CorrelationList } from '../components/CorrelationList';
import { ModelCard } from '../components/ModelCard';

/**
 * E25 time-money correlation engine. The page answers one question in plain words (does being busy cost you
 * money, and how much) and keeps the statistics in a section that opens on request.
 */
export function TimeMoneyPage() {
  const { data, isLoading, error } = useQuery({ queryKey: timeMoneyKey, queryFn: timeMoneyApi.overview });
  return (
    <div>
      <PageHeader
        title="Time & money"
        description="Busy days often cost more: takeaways, rides, snacks. DayOra compares how busy your days are with what you spend, and warns you before a busy week."
        guide={[
          { icon: Activity, title: 'How busy you are', text: 'Every day gets a score from 0 to 100 from classes, plans, work shifts, deadlines and late nights.' },
          { icon: Wallet, title: 'What it costs', text: 'DayOra compares what you spend on busy days with calm days, and shows only links it is sure about.' },
          { icon: PiggyBank, title: 'Be ready', text: 'Before a busy week you see what it usually costs and can put that money aside in one tap.' },
        ]}
      />
      {error && <ErrorBanner error={error} />}
      {isLoading && <Spinner label="Reading your calendar and spending" />}
      {data && (
        <>
          <SummaryHero today={data.today} correlations={data.correlations} />
          {data.heavyWeek && <HeavyWeekBanner heavy={data.heavyWeek} />}
          <NextDays days={data.nextDays} />
          <div className="mb-6 grid gap-6 xl:grid-cols-2">
            <SpendingShifts items={data.correlations} />
            <WeeklyChart weeks={data.weeks} />
          </div>
          <details className="group card p-0">
            <summary className="flex cursor-pointer list-none items-center gap-3 p-5">
              <span className="grid h-9 w-9 place-items-center rounded-xl bg-indigo-500/10 text-indigo-600 dark:text-indigo-300"><FlaskConical className="h-5 w-5" aria-hidden /></span>
              <span className="flex-1">
                <span className="block font-semibold">The numbers behind this</span>
                <span className="block text-sm text-muted">Correlation per category and the spending prediction model, with how accurate it is.</span>
              </span>
              <ChevronDown className="h-5 w-5 text-muted transition-transform group-open:rotate-180" aria-hidden />
            </summary>
            <div className="grid gap-6 border-t border-border/70 p-5 xl:grid-cols-[minmax(0,1fr)_400px]">
              <CorrelationList items={data.correlations} historyDays={data.historyDays} />
              <ModelCard model={data.model} />
            </div>
          </details>
        </>
      )}
    </div>
  );
}
