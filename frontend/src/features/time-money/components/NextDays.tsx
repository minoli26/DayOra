import { CalendarDays } from 'lucide-react';
import { Card, CardHeader } from '@/components/ui';
import { busyLevel, busyReasons, type BusyDay } from '../api';

const DAY = new Intl.DateTimeFormat('en', { weekday: 'short' });
const DATE = new Intl.DateTimeFormat('en', { day: 'numeric' });
const LEVELS = [
  { label: 'Calm', bar: 'bg-emerald-500' },
  { label: 'Normal', bar: 'bg-sky-500' },
  { label: 'Busy', bar: 'bg-amber-500' },
  { label: 'Very busy', bar: 'bg-rose-500' },
];

/** E25-01 the next two weeks, one bar a day coloured by how busy it is. */
export function NextDays({ days }: { days: BusyDay[] }) {
  return (
    <Card className="mb-6">
      <CardHeader title="Your next two weeks" icon={<CalendarDays className="h-5 w-5" />}
        subtitle="How full each day is, from classes, plans, work shifts, deadlines and late nights. Busy days are where extra spending usually happens." />
      <div aria-label="Busyness of the next 14 days" className="flex items-end gap-1.5 overflow-x-auto pb-1">
        {days.map((d, i) => {
          const level = busyLevel(d.busyness);
          return (
            <div key={d.date} className="flex min-w-[2.6rem] flex-1 flex-col items-center gap-1"
                 title={`${level.label} (${d.busyness}/100)${busyReasons(d).length ? `: ${busyReasons(d).join(', ')}` : ''}`}>
              <span className="text-[11px] font-bold text-muted">{d.busyness}</span>
              <div className="flex h-28 w-full items-end rounded-xl bg-surface-2">
                <div className={`w-full rounded-xl ${level.bar}`} style={{ height: `${Math.max(5, d.busyness)}%` }} />
              </div>
              <span className={`text-[11px] font-semibold ${i === 0 ? 'text-brand' : ''}`}>{i === 0 ? 'Today' : DAY.format(new Date(d.date))}</span>
              <span className="text-[10px] text-muted">{DATE.format(new Date(d.date))}</span>
            </div>
          );
        })}
      </div>
      <div className="mt-3 flex flex-wrap gap-x-4 gap-y-1 text-xs text-muted">
        {LEVELS.map((l) => <span key={l.label} className="inline-flex items-center gap-1.5"><span className={`h-2.5 w-2.5 rounded-full ${l.bar}`} aria-hidden />{l.label}</span>)}
      </div>
    </Card>
  );
}
