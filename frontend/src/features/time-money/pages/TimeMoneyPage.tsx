import { useQuery } from '@tanstack/react-query';
import { Activity, BarChart3, PiggyBank } from 'lucide-react';
import { ErrorBanner, PageHeader, Spinner } from '@/components/ui';
import { timeMoneyApi, timeMoneyKey } from '../api';
import { BusynessHero } from '../components/BusynessHero';
import { HeavyWeekBanner } from '../components/HeavyWeekBanner';
import { WeeklyChart } from '../components/WeeklyChart';
import { CorrelationList } from '../components/CorrelationList';
import { ModelCard } from '../components/ModelCard';

/** E25 time-money correlation engine. */
export function TimeMoneyPage() {
  const { data, isLoading, error } = useQuery({ queryKey: timeMoneyKey, queryFn: timeMoneyApi.overview });
  return (
    <div>
      <PageHeader
        title="Time & money"
        description="How busy your days are, and how that changes what you spend."
        guide={[
          { icon: Activity, title: 'Busyness score', text: 'Every day gets 0-100 from classes, shifts, deadlines and late nights.' },
          { icon: BarChart3, title: 'Your pattern', text: 'DayOra checks which spending rises on busy days, only when the data is strong enough.' },
          { icon: PiggyBank, title: 'Be ready', text: 'Before a heavy week you see what it usually costs and can put the money aside.' },
        ]}
      />
      {error && <ErrorBanner error={error} />}
      {isLoading && <Spinner label="Reading your calendar and spending" />}
      {data && (
        <>
          {data.heavyWeek && <HeavyWeekBanner heavy={data.heavyWeek} />}
          <BusynessHero today={data.today} days={data.nextDays} />
          <div className="mb-6"><WeeklyChart weeks={data.weeks} /></div>
          <div className="grid gap-6 xl:grid-cols-[minmax(0,1fr)_400px]">
            <CorrelationList items={data.correlations} historyDays={data.historyDays} />
            <ModelCard model={data.model} />
          </div>
        </>
      )}
    </div>
  );
}
