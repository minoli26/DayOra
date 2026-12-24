import { useState } from 'react';
import { BookOpen, ChevronDown, GraduationCap } from 'lucide-react';
import { Badge, Button, Card, CardHeader, EmptyState } from '@/components/ui';
import { formatDate } from '@/lib/format';
import { daysLeftText, hours, RISK_LABEL, RISK_TONE, type PlanItem } from '../api';
import { textTint } from '@/lib/tint';

const PARTS = [
  { key: 'urgency', label: 'Urgency', weight: 40 },
  { key: 'weight', label: 'Grade weight', weight: 25 },
  { key: 'effort', label: 'Work left', weight: 20 },
  { key: 'difficulty', label: 'Difficulty', weight: 15 },
] as const;

/** E24-01 every item with its priority score, the parts of the score and how much of its work is planned. */
export function PriorityList({ items }: { items: PlanItem[] }) {
  const [all, setAll] = useState(false);
  const shown = all ? items : items.slice(0, 5);
  return (
    <Card>
      <CardHeader title="What comes first" subtitle="Most important first: closer deadlines, bigger grades and more work left go to the top." />
      {items.length === 0 ? (
        <EmptyState icon={<GraduationCap className="h-6 w-6" />} title="Nothing to plan" description="Add assignments or exams with due dates and DayOra plans the study time for you." />
      ) : (
        <ol className="space-y-3">
          {shown.map((i, n) => {
            const planned = i.acceptedMinutes + i.proposedMinutes;
            const share = i.remainingMinutes === 0 ? 100 : Math.min(100, Math.round((planned / i.remainingMinutes) * 100));
            return (
              <li key={i.id} className="rounded-2xl border border-border/70 bg-surface p-4 transition hover:border-emerald-400/60 hover:shadow-sm">
                <div className="flex items-start gap-3">
                  <div className="relative grid h-12 w-12 shrink-0 place-items-center rounded-2xl bg-gradient-to-br from-emerald-700 to-teal-700 text-white shadow-sm">
                    <span className="text-lg font-extrabold">{Math.round(i.priority.score)}</span>
                    <span className="absolute -left-1.5 -top-1.5 grid h-5 w-5 place-items-center rounded-full bg-fg text-[10px] font-bold text-bg">{n + 1}</span>
                  </div>
                  <div className="min-w-0 flex-1">
                    <p className="truncate font-semibold">{i.title}</p>
                    <p className="mt-0.5 flex flex-wrap items-center gap-x-2 gap-y-1 text-xs text-muted">
                      <span className="inline-flex items-center gap-1 font-semibold" style={textTint(i.color)}>
                        {i.kind === 'EXAM' ? <GraduationCap className="h-3.5 w-3.5" aria-hidden /> : <BookOpen className="h-3.5 w-3.5" aria-hidden />}{i.moduleCode}
                      </span>
                      <span>{i.kind === 'EXAM' ? 'Exam' : 'Due'} {formatDate(i.deadline, { weekday: 'short', day: 'numeric', month: 'short' })}</span>
                      <span>· {daysLeftText(i.priority.daysLeft)}</span>
                      <span>· {hours(i.remainingMinutes)} left of {i.effortHours} h</span>
                    </p>
                  </div>
                  <Badge tone={RISK_TONE[i.risk.level]}>{RISK_LABEL[i.risk.level]}</Badge>
                </div>
                <details className="group mt-2">
                  <summary className="flex w-fit cursor-pointer list-none items-center gap-1 text-xs font-semibold text-emerald-700 dark:text-emerald-300">
                    <ChevronDown className="h-3.5 w-3.5 transition-transform group-open:rotate-180" aria-hidden />Why this score
                  </summary>
                <div className="mt-2 grid grid-cols-2 gap-x-4 gap-y-1.5 sm:grid-cols-4" aria-label="Parts of the priority score">
                  {PARTS.map((p) => (
                    <div key={p.key}>
                      <div className="flex justify-between text-[11px] text-muted"><span>{p.label}</span><span className="font-semibold text-fg">{Math.round(i.priority[p.key] * 100)}%</span></div>
                      <div className="mt-0.5 h-1.5 rounded-full bg-border/60"><div className="h-full rounded-full bg-emerald-500" style={{ width: `${i.priority[p.key] * 100}%` }} /></div>
                    </div>
                  ))}
                </div>
                <p className="mt-1.5 text-[11px] text-muted">Score = 40% urgency + 25% grade weight + 20% work left + 15% difficulty.</p>
                </details>
                <div className="mt-3">
                  <div className="flex justify-between text-xs"><span className="text-muted">Planned</span><span className="font-semibold">{hours(planned)} of {hours(i.remainingMinutes)}</span></div>
                  <div className="mt-1 flex h-2 overflow-hidden rounded-full bg-border/60" role="progressbar" aria-valuenow={share} aria-valuemin={0} aria-valuemax={100} aria-label={`${i.title} planned`}>
                    <div className="bg-emerald-600" style={{ width: `${i.remainingMinutes ? Math.min(100, (i.acceptedMinutes / i.remainingMinutes) * 100) : 0}%` }} />
                    <div className="bg-emerald-300 dark:bg-emerald-700" style={{ width: `${i.remainingMinutes ? Math.min(100, (i.proposedMinutes / i.remainingMinutes) * 100) : 0}%` }} />
                  </div>
                  {i.unplannedMinutes > 0 && <p className="mt-1 text-xs text-amber-700 dark:text-amber-300">{hours(i.unplannedMinutes)} did not fit in the next days.</p>}
                </div>
              </li>
            );
          })}
        </ol>
      )}
      {items.length > 5 && (
        <Button variant="ghost" size="sm" className="mt-3 w-full" onClick={() => setAll((a) => !a)}>
          {all ? 'Show fewer' : `Show all ${items.length}`}
        </Button>
      )}
    </Card>
  );
}
