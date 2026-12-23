import { useQuery } from '@tanstack/react-query';
import { Gauge, Lightbulb, Scale } from 'lucide-react';
import { EmptyState, ErrorBanner, PageHeader, Spinner } from '@/components/ui';
import { lifeBalanceApi, lifeBalanceKey } from '../api';
import { BalanceHero } from '../components/BalanceHero';
import { WeakestBanner } from '../components/WeakestBanner';
import { DimensionCards } from '../components/DimensionCards';
import { HistoryChart } from '../components/HistoryChart';
import { WeightsCard } from '../components/WeightsCard';

/** E26 Life Balance Score. */
export function LifeBalancePage() {
  const { data, isLoading, error } = useQuery({ queryKey: lifeBalanceKey, queryFn: lifeBalanceApi.overview });
  const week = data && (data.current?.score != null ? data.current : data.lastWeek);
  return (
    <div>
      <PageHeader
        title="Life balance"
        description="One score for how your money, tasks, studies and well-being are going this week."
        guide={[
          { icon: Gauge, title: 'Four areas', text: 'Budgets and savings, tasks on time, study and quizzes, sleep, rest and habits.' },
          { icon: Scale, title: 'Your weights', text: 'Decide how much each area counts. Areas without data are left out, never counted as zero.' },
          { icon: Lightbulb, title: 'One next step', text: 'DayOra points to your weakest area and suggests one thing to do about it.' },
        ]}
      />
      {error && <ErrorBanner error={error} />}
      {isLoading && <Spinner label="Working out your balance" />}
      {data && !week && (
        <div className="card mb-6 p-6">
          <EmptyState icon={<Gauge className="h-6 w-6" />} title="Your first score appears tomorrow"
            description="DayOra scores each day once it is over. Add a budget, plan some study or a habit to fill in more areas." />
        </div>
      )}
      {data && week && (
        <>
          <BalanceHero week={week} change={data.change} isCurrent={week === data.current} />
          {data.weakest && <WeakestBanner s={data.weakest} />}
          <DimensionCards dims={week.dimensions} weights={data.weights} />
        </>
      )}
      {data && (
        <div className="grid gap-6 xl:grid-cols-[minmax(0,1fr)_380px]">
          <HistoryChart history={data.history} />
          <WeightsCard weights={data.weights} />
        </div>
      )}
    </div>
  );
}
