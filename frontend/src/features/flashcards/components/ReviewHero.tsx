import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { CalendarCheck, CalendarPlus, Clock3, Layers } from 'lucide-react';
import { Button, ErrorBanner } from '@/components/ui';
import { formatTime } from '@/lib/format';
import { flashcardApi, reviewsKey } from '../api';

const DAY = new Intl.DateTimeFormat('en', { weekday: 'short' });

/** E13-04 cards due now, the next 7 days, and a review session placed in a free slot of the calendar. */
export function ReviewHero() {
  const qc = useQueryClient();
  const { data } = useQuery({ queryKey: reviewsKey, queryFn: flashcardApi.reviews });
  const plan = useMutation({
    mutationFn: flashcardApi.planReview,
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['flashcards'] }); qc.invalidateQueries({ queryKey: ['calendar'] }); qc.invalidateQueries({ queryKey: ['today'] }); },
  });
  const due = data?.due ?? 0;
  const days = data?.nextDays ?? [];
  const max = Math.max(1, ...days.map((d) => d.due));
  const planned = data?.planned;
  return (
    <section aria-label="Reviews due" className="relative mb-6 overflow-hidden rounded-3xl bg-gradient-to-br from-violet-700 via-indigo-700 to-sky-700 p-6 text-white shadow-glow sm:p-8">
      <div className="pointer-events-none absolute -right-16 -top-20 h-64 w-64 rounded-full bg-white/10 blur-2xl" aria-hidden />
      <div className="relative grid gap-6 md:grid-cols-[1fr_auto] md:items-end">
        <div>
          <p className="flex items-center gap-2 text-sm font-medium text-white/85"><Layers className="h-4 w-4" aria-hidden />Due for review</p>
          <p className="mt-1 text-5xl font-extrabold tracking-tight">{due}<span className="ml-2 text-lg font-semibold text-white/85">{due === 1 ? 'card' : 'cards'}</span></p>
          <p className="mt-2 font-semibold">{due === 0 ? 'All caught up - nothing to review right now.' : 'Review them before you forget: a few minutes is enough.'}</p>
          <div className="mt-4 flex flex-wrap items-center gap-3">
            {planned ? (
              <p className="inline-flex items-center gap-2 rounded-2xl bg-white/15 px-3 py-2 text-sm font-semibold">
                <CalendarCheck className="h-4 w-4" aria-hidden />Review planned {new Date(planned.plannedStart).toDateString() === new Date().toDateString() ? 'today' : DAY.format(new Date(planned.plannedStart))} at {formatTime(planned.plannedStart)} · {planned.plannedMinutes} min
              </p>
            ) : due > 0 && (
              <Button variant="secondary" icon={<CalendarPlus className="h-4 w-4" />} loading={plan.isPending} onClick={() => plan.mutate()}>Plan a review in my free time</Button>
            )}
            {planned && <Link to="/calendar" className="text-sm font-semibold text-white/90 underline-offset-4 hover:underline">See calendar</Link>}
          </div>
          {plan.error && <div className="mt-3 rounded-xl bg-white/95 text-fg"><ErrorBanner error={plan.error} /></div>}
        </div>
        <div aria-label="Cards due in the next 7 days" className="flex items-end gap-2">
          {days.map((d, i) => (
            <div key={d.date} className="flex w-9 flex-col items-center gap-1" title={`${d.due} due`}>
              <span className="text-xs font-bold">{d.due || ''}</span>
              <div className="flex h-20 w-full items-end rounded-lg bg-white/10">
                <div className="w-full rounded-lg bg-white/90 transition-all" style={{ height: `${d.due ? Math.max(8, (d.due / max) * 100) : 0}%` }} />
              </div>
              <span className="text-[11px] font-medium text-white/80">{i === 0 ? 'Today' : DAY.format(new Date(d.date))}</span>
            </div>
          ))}
        </div>
      </div>
      {due > 0 && !planned && <p className="relative mt-4 flex items-center gap-1.5 text-xs text-white/80"><Clock3 className="h-3.5 w-3.5" aria-hidden />DayOra finds the first free slot in your calendar and adds a study session.</p>}
    </section>
  );
}
