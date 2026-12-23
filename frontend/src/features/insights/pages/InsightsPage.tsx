import { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { ChevronDown, CircleHelp, Filter, Lightbulb, ListOrdered, MousePointerClick, SlidersHorizontal, ThumbsUp } from 'lucide-react';
import { Button, EmptyState, ErrorBanner, PageHeader, Select, Spinner, Tabs, Toggle } from '@/components/ui';
import { cn } from '@/lib/cn';
import { insightApi, type Severity } from '../api';
import { InsightCard } from '../components/InsightCard';
import { PriorityHelper } from '../components/PriorityHelper';
import { RulesPanel } from '../components/RulesPanel';
import { SEVERITIES, TYPE_LABELS, typeLabel } from '../utils';

const GUIDE = [
  { icon: Lightbulb, title: 'DayOra watches for you', text: 'It checks your budgets, bills, deadlines and spending, and speaks up when something needs you.' },
  { icon: MousePointerClick, title: 'One click to fix it', text: 'Use the button on a card to solve it, or the cross to hide the card.' },
  { icon: ThumbsUp, title: 'It learns from you', text: 'Tell it what was useful. You will see more of that and less of the rest.' },
];
const COUNT_TONES: Record<Severity, string> = {
  CRITICAL: 'border-danger/30 bg-danger/5 text-danger', WARNING: 'border-warning/30 bg-warning/5 text-warning', INFO: 'border-brand/25 bg-brand/5 text-brand',
};

type Tab = 'feed' | 'first' | 'rules';

/** Insights feed, priority helper and rule switches (E21-07, E21-10). */
export function InsightsPage() {
  const [params, setParams] = useSearchParams();
  const raw = params.get('tab');
  const tab: Tab = raw === 'first' || raw === 'rules' ? raw : 'feed';
  return (
    <>
      <PageHeader title="Insights" description="Advice from your own money, time and deadlines, always with the reason." guide={GUIDE} />
      <Tabs<Tab> value={tab} onChange={(t) => setParams(t === 'feed' ? {} : { tab: t })}
                 tabs={[
                   { value: 'feed', label: <TabLabel icon={Lightbulb} text="Insights" /> },
                   { value: 'first', label: <TabLabel icon={ListOrdered} text="What to do first" /> },
                   { value: 'rules', label: <TabLabel icon={SlidersHorizontal} text="Rules" /> },
                 ]} />
      {tab === 'feed' ? <Feed /> : tab === 'first' ? <PriorityHelper /> : <RulesPanel />}
    </>
  );
}

function TabLabel({ icon: Icon, text }: { icon: typeof CircleHelp; text: string }) {
  return <span className="inline-flex items-center gap-2"><Icon className="h-4 w-4" aria-hidden />{text}</span>;
}

function Feed() {
  const [params] = useSearchParams();
  const [type, setType] = useState('');
  const [severity, setSeverity] = useState('');
  const [history, setHistory] = useState(false);
  const [showFilters, setShowFilters] = useState(false);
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

  const all = data ?? [];
  const filtered = Boolean(type || severity);
  const types = [...new Set([...Object.keys(TYPE_LABELS), ...(data ?? []).map((i) => i.type)])];
  return (
    <div className="flex flex-col gap-4">
      {all.length > 0 && !filtered && (
        <ul className="grid grid-cols-3 gap-2 sm:gap-3">
          {SEVERITIES.map((s) => {
            const count = all.filter((i) => i.severity === s.value).length;
            return (
              <li key={s.value}>
                {/* a count is also a shortcut: it shows only that group */}
                <button type="button" onClick={() => setSeverity(s.value)} disabled={count === 0}
                        className={cn('w-full rounded-2xl border p-3 text-left transition hover:-translate-y-0.5 hover:shadow-md sm:p-4', COUNT_TONES[s.value], count === 0 && 'opacity-60')}>
                  <p className="text-2xl font-extrabold sm:text-3xl">{count}</p>
                  <p className="text-xs font-semibold sm:text-sm">{s.label}</p>
                </button>
              </li>
            );
          })}
        </ul>
      )}
      <div className="flex flex-wrap items-center gap-2">
        <Button variant="ghost" size="sm" icon={<Filter className="h-4 w-4" />} aria-expanded={showFilters || filtered} onClick={() => setShowFilters((v) => !v)}>
          Filter{filtered ? ' (on)' : ''}<ChevronDown className={cn('h-4 w-4 transition-transform', (showFilters || filtered) && 'rotate-180')} aria-hidden />
        </Button>
        {filtered && <Button variant="ghost" size="sm" onClick={() => { setType(''); setSeverity(''); }}>Show everything</Button>}
      </div>
      {(showFilters || filtered) && (
        <div className="card grid gap-3 p-4 sm:grid-cols-3 sm:items-end">
          <Select label="Type" value={type} onChange={(e) => setType(e.target.value)}>
            <option value="">Everything</option>
            {types.map((t) => <option key={t} value={t}>{typeLabel(t)}</option>)}
          </Select>
          <Select label="Severity" value={severity} onChange={(e) => setSeverity(e.target.value)}>
            <option value="">Any</option>
            {SEVERITIES.map((s) => <option key={s.value} value={s.value}>{s.label}</option>)}
          </Select>
          <Toggle label="Show old ones too" checked={history} onChange={setHistory} />
        </div>
      )}
      <ErrorBanner error={error} />
      {isLoading && <Spinner />}
      {data?.length === 0 && (
        <EmptyState icon={<Lightbulb className="h-8 w-8" />} title="No insights right now"
                    description={filtered ? 'Nothing matches these filters.' : 'You are on track. DayOra tells you when a budget, bill or deadline needs attention.'} />
      )}
      {SEVERITIES.map((s) => {
        const group = all.filter((i) => i.severity === s.value);
        return group.length > 0 && (
          <section key={s.value} aria-label={s.label} className="mt-2">
            <div className="mb-3">
              <h2 className="text-lg font-bold tracking-tight">{s.label}</h2>
              <p className="text-sm text-muted">{s.hint}</p>
            </div>
            <div className={cn('grid items-start gap-4', s.value === 'INFO' && 'md:grid-cols-2')}>
              {group.map((i) => <InsightCard key={i.id} insight={i} focused={i.id === params.get('open')} />)}
            </div>
          </section>
        );
      })}
    </div>
  );
}
