import { CalendarCheck2, CheckCheck, RefreshCw, Sparkles, TriangleAlert, Wand2 } from 'lucide-react';
import { Button, ErrorBanner } from '@/components/ui';
import { formatDate, formatTime } from '@/lib/format';
import { hours, type PlanView } from '../api';

/** E24 summary: planned hours this week, what waits for review, risky deadlines and the plan actions. */
export function PlanHero({ view, onGenerate, onAcceptAll, onReplan, busy, error }: {
  view?: PlanView;
  onGenerate: () => void;
  onAcceptAll: () => void;
  onReplan: () => void;
  busy: 'generate' | 'accept' | 'replan' | null;
  error?: unknown;
}) {
  const proposed = view?.blocks.filter((b) => b.status === 'PROPOSED') ?? [];
  const atRisk = view?.items.filter((i) => i.risk.level === 'HIGH').length ?? 0;
  const total = (view?.acceptedMinutes ?? 0) + (view?.proposedMinutes ?? 0);
  const last = view?.settings.lastReplanAt;
  return (
    <section aria-label="Study plan summary" className="relative mb-6 overflow-hidden rounded-3xl bg-gradient-to-br from-emerald-700 via-teal-700 to-cyan-700 p-6 text-white shadow-glow sm:p-8">
      <div className="pointer-events-none absolute -right-16 -top-20 h-64 w-64 rounded-full bg-white/10 blur-2xl" aria-hidden />
      <div className="pointer-events-none absolute -bottom-24 left-1/4 h-56 w-56 rounded-full bg-cyan-300/20 blur-3xl" aria-hidden />
      <div className="relative grid gap-6 lg:grid-cols-[1fr_auto] lg:items-end">
        <div>
          <p className="flex items-center gap-2 text-sm font-medium text-white/85"><Sparkles className="h-4 w-4" aria-hidden />Your next {view?.settings.horizonDays ?? 7} days</p>
          <p className="mt-1 text-5xl font-extrabold tracking-tight">{view ? hours(total) : '…'}<span className="ml-2 text-lg font-semibold text-white/85">of study planned</span></p>
          <p className="mt-2 max-w-xl font-medium text-white/90">
            {!view ? 'Looking at your deadlines and free time…' : proposed.length > 0
              ? `${proposed.length} new ${proposed.length === 1 ? 'block waits' : 'blocks wait'} for your review. Accept them to add them to your calendar.`
              : total > 0 ? 'Everything is in your calendar. DayOra re-plans when deadlines or your timetable change.'
                : 'Make a plan: DayOra fits your assignments and exams into your free time, most important first.'}
          </p>
          <div className="mt-5 flex flex-wrap gap-3">
            {proposed.length > 0 && (
              <Button variant="secondary" icon={<CheckCheck className="h-4 w-4" />} loading={busy === 'accept'} onClick={onAcceptAll}>
                Accept all {proposed.length}
              </Button>
            )}
            {view && <Button variant={proposed.length > 0 ? 'ghost' : 'secondary'} className={proposed.length > 0 ? 'text-white hover:bg-white/15' : undefined}
              icon={<Wand2 className="h-4 w-4" />} loading={busy === 'generate'} onClick={onGenerate}>
              {view.blocks.length > 0 ? 'Make a new plan' : 'Make my plan'}
            </Button>}
            {view && view.acceptedMinutes > 0 && (
              <Button variant="ghost" className="text-white hover:bg-white/15" icon={<RefreshCw className="h-4 w-4" />} loading={busy === 'replan'} onClick={onReplan}>Re-plan now</Button>
            )}
          </div>
          {error != null && <div className="mt-3 rounded-xl bg-white/95 text-fg"><ErrorBanner error={error} /></div>}
        </div>
        <dl className="grid grid-cols-3 gap-3 text-center">
          <Stat icon={<CalendarCheck2 className="h-4 w-4" />} label="In calendar" value={hours(view?.acceptedMinutes ?? 0)} />
          <Stat icon={<Sparkles className="h-4 w-4" />} label="To review" value={hours(view?.proposedMinutes ?? 0)} />
          <Stat icon={<TriangleAlert className="h-4 w-4" />} label="At risk" value={String(atRisk)} alert={atRisk > 0} />
        </dl>
      </div>
      {last && (
        <p className="relative mt-5 text-xs text-white/80">
          Last automatic re-plan {formatDate(last, { weekday: 'short', day: 'numeric', month: 'short' })} {formatTime(last)}: {view?.settings.lastReplanReason}
        </p>
      )}
    </section>
  );
}

function Stat({ icon, label, value, alert }: { icon: React.ReactNode; label: string; value: string; alert?: boolean }) {
  return (
    <div className={`min-w-24 rounded-2xl px-3 py-3 ring-1 ${alert ? 'bg-rose-500/30 ring-rose-200/50' : 'bg-white/10 ring-white/15'}`}>
      <dt className="flex items-center justify-center gap-1.5 text-xs font-medium text-white/80">{icon}{label}</dt>
      <dd className="mt-1 text-2xl font-extrabold">{value}</dd>
    </div>
  );
}
