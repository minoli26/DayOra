import { useQuery } from '@tanstack/react-query';
import { Target, TrendingUp } from 'lucide-react';
import { Card, CardHeader, Spinner } from '@/components/ui';
import { formatDate } from '@/lib/format';
import { quizApi, quizKeys } from '../api';
import { SourceChip } from './SourceChip';

/** E12-06 topics answered wrong most often, with the page to re-read. */
export function WeakTopicsCard({ moduleId }: { moduleId?: string }) {
  const { data = [], isLoading } = useQuery({ queryKey: quizKeys.weak(moduleId), queryFn: () => quizApi.weakTopics(moduleId) });
  return (
    <Card>
      <CardHeader title="Weak topics" subtitle="Where your quiz answers go wrong most" icon={<Target className="h-4 w-4" />} />
      {isLoading ? <Spinner /> : data.length === 0 ? (
        <div className="flex items-center gap-3 rounded-2xl bg-success/10 p-4 text-sm">
          <TrendingUp className="h-5 w-5 shrink-0 text-success" aria-hidden />
          <p>No weak topics yet. Take a quiz and the topics you miss will show up here, with the page to re-read.</p>
        </div>
      ) : (
        <ul className="flex flex-col gap-3">
          {data.slice(0, 6).map((t) => {
            const pct = Math.round(t.accuracy * 100);
            return (
              <li key={t.topic} className="rounded-2xl border border-border p-3">
                <div className="flex items-center justify-between gap-3">
                  <p className="min-w-0 truncate font-semibold">{t.topic}</p>
                  <span className={pct < 34 ? 'text-sm font-bold text-danger' : 'text-sm font-bold text-warning'}>{pct}% right</span>
                </div>
                <div className="mt-2 h-2 overflow-hidden rounded-full bg-danger/15" role="progressbar" aria-label={`${t.topic} accuracy`} aria-valuenow={pct} aria-valuemin={0} aria-valuemax={100}>
                  <div className="h-full rounded-full bg-gradient-to-r from-amber-500 to-emerald-500" style={{ width: `${Math.max(4, pct)}%` }} />
                </div>
                <div className="mt-2 flex flex-wrap items-center gap-2 text-xs text-muted">
                  <span>{t.wrong} of {t.asked} wrong · last {formatDate(t.lastSeen, { day: 'numeric', month: 'short' })}</span>
                  <SourceChip source={t.source} label="Re-read" />
                </div>
              </li>
            );
          })}
        </ul>
      )}
    </Card>
  );
}
