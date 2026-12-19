import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Plus } from 'lucide-react';
import { Segmented, Spinner } from '@/components/ui';
import { dayLabel, formatTime, isoDate } from '@/lib/format';
import { calendarApi, type FreeSlot } from '../api';

interface Props {
  from: string;
  to: string;
  onPick: (slot: { start: string; end: string }) => void;
}

const length = (minutes: number) => [Math.floor(minutes / 60) && `${Math.floor(minutes / 60)} h`, minutes % 60 && `${minutes % 60} min`].filter(Boolean).join(' ');
const LENGTHS = [30, 60, 120, 180].map((m) => ({ value: String(m), label: length(m) }));

/** Free time in the visible range, inside waking hours and with a 10-minute buffer around busy blocks (E18-05). */
export function FreeTimePanel({ from, to, onPick }: Props) {
  const [minimum, setMinimum] = useState('60');
  const minMinutes = Number(minimum);
  const { data = [], isLoading } = useQuery({
    queryKey: ['calendar', 'free', from, to, minMinutes],
    queryFn: () => calendarApi.freeSlots(from, to, minMinutes),
  });
  const days = new Map<string, FreeSlot[]>();
  data.slice(0, 30).forEach((s) => {
    const day = isoDate(new Date(s.start));
    days.set(day, [...(days.get(day) ?? []), s]);
  });
  return (
    <div>
      <div className="mb-4 flex flex-wrap items-center gap-3 text-sm">
        <span className="font-medium">I need at least</span>
        <Segmented label="Length of the free time" value={minimum} onChange={setMinimum} options={LENGTHS} />
      </div>
      {isLoading ? <Spinner /> : days.size === 0 ? (
        <p className="text-sm text-muted">No free block of {length(minMinutes)} in these days. Try a shorter one.</p>
      ) : (
        <ul className="grid gap-x-6 gap-y-4 sm:grid-cols-2 lg:grid-cols-3">
          {[...days.entries()].map(([day, slots]) => (
            <li key={day}>
              <p className="mb-1.5 text-sm font-semibold">{dayLabel(day)}</p>
              <div className="flex flex-col gap-1.5">
                {slots.map((s) => (
                  <button key={s.start} type="button"
                    onClick={() => onPick({ start: s.start, end: new Date(new Date(s.start).getTime() + minMinutes * 60_000).toISOString() })}
                    className="group flex items-center justify-between gap-2 rounded-xl border border-success/25 bg-success/5 px-3 py-2 text-left text-sm transition hover:border-success/60">
                    <span className="font-medium tabular-nums">{formatTime(s.start)} – {formatTime(s.end)}</span>
                    <span className="flex items-center gap-1 text-xs text-muted">{length(s.minutes)}<Plus className="h-3.5 w-3.5 text-success" aria-label="Plan something here" /></span>
                  </button>
                ))}
              </div>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
