import { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { Lightbulb } from 'lucide-react';
import { EmptyState, ErrorBanner, PageHeader, Select, Spinner, Tabs, Toggle } from '@/components/ui';
import { insightApi } from '../api';
import { InsightCard } from '../components/InsightCard';
import { PriorityHelper } from '../components/PriorityHelper';
import { RulesPanel } from '../components/RulesPanel';
import { SEVERITIES, TYPE_LABELS, typeLabel } from '../utils';

type Tab = 'feed' | 'first' | 'rules';

/** Insights feed, priority helper and rule switches (E21-07, E21-10). */
export function InsightsPage() {
  const [params, setParams] = useSearchParams();
  const raw = params.get('tab');
  const tab: Tab = raw === 'first' || raw === 'rules' ? raw : 'feed';
  return (
    <>
      <PageHeader title="Insights" description="Advice from your own money, time and deadlines, always with the reason." />
      <Tabs<Tab> value={tab} onChange={(t) => setParams(t === 'feed' ? {} : { tab: t })}
                 tabs={[{ value: 'feed', label: 'Insights' }, { value: 'first', label: 'What to do first' }, { value: 'rules', label: 'Rules' }]} />
      {tab === 'feed' ? <Feed /> : tab === 'first' ? <PriorityHelper /> : <RulesPanel />}
    </>
  );
}

function Feed() {
  const [type, setType] = useState('');
  const [severity, setSeverity] = useState('');
  const [history, setHistory] = useState(false);
  const { data, error, isLoading } = useQuery({
    queryKey: ['insights', 'list', type, severity, history],
    queryFn: () => insightApi.list({ type: type || undefined, severity: severity || undefined, history }),
    staleTime: 0,
  });

  // "New" stays visible while the page is open; the next visit shows them as seen
  const loaded = !!data;
  useEffect(() => {
    if (loaded) void insightApi.seen().catch(() => undefined);
  }, [loaded]);

  const types = [...new Set([...Object.keys(TYPE_LABELS), ...(data ?? []).map((i) => i.type)])];
  return (
    <div className="flex flex-col gap-4">
      <div className="grid gap-3 sm:grid-cols-3 sm:items-end">
        <Select label="Type" value={type} onChange={(e) => setType(e.target.value)}>
          <option value="">All types</option>
          {types.map((t) => <option key={t} value={t}>{typeLabel(t)}</option>)}
        </Select>
        <Select label="Severity" value={severity} onChange={(e) => setSeverity(e.target.value)}>
          <option value="">All severities</option>
          {SEVERITIES.map((s) => <option key={s.value} value={s.value}>{s.label}</option>)}
        </Select>
        <Toggle label="Show history" checked={history} onChange={setHistory} />
      </div>
      <ErrorBanner error={error} />
      {isLoading && <Spinner />}
      {data?.length === 0 && (
        <EmptyState icon={<Lightbulb className="h-8 w-8" />} title="No insights right now"
                    description={type || severity ? 'Nothing matches these filters.' : 'You are on track. DayOra tells you when a budget, bill or deadline needs attention.'} />
      )}
      {data?.map((i) => <InsightCard key={i.id} insight={i} />)}
    </div>
  );
}
