import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Clock } from 'lucide-react';
import { Select, Spinner } from '@/components/ui';
import { calendarApi } from '../api';
import { slotLabel } from '../utils';

interface Props {
  from: string;
  to: string;
  onPick: (slot: { start: string; end: string }) => void;
}

/** Free time in the visible range, inside waking hours and with a 10-minute buffer around busy blocks (E18-05). */
export function FreeTimePanel({ from, to, onPick }: Props) {
  const [minMinutes, setMinMinutes] = useState(60);
  const { data = [], isLoading } = useQuery({
    queryKey: ['calendar', 'free', from, to, minMinutes],
    queryFn: () => calendarApi.freeSlots(from, to, minMinutes),
  });
  const total = data.reduce((sum, s) => sum + s.minutes, 0);
  return (
    <div className="space-y-3">
      <Select label="At least" value={minMinutes} onChange={(e) => setMinMinutes(Number(e.target.value))}>
        {[30, 60, 90, 120, 180].map((m) => <option key={m} value={m}>{m >= 60 ? `${m / 60} h` : `${m} min`}</option>)}
      </Select>
      {isLoading ? <Spinner /> : (
        <>
          <p className="text-xs text-muted">{data.length} free blocks, {Math.round(total / 60)} h in total</p>
          <ul className="max-h-72 space-y-1 overflow-y-auto pr-1">
            {data.slice(0, 30).map((s) => (
              <li key={s.start}>
                <button type="button" onClick={() => onPick({ start: s.start, end: new Date(new Date(s.start).getTime() + minMinutes * 60_000).toISOString() })}
                  className="flex w-full items-center gap-2 rounded-lg px-2 py-1.5 text-left text-xs hover:bg-surface-2">
                  <Clock className="h-3.5 w-3.5 text-success" aria-hidden />
                  <span className="flex-1">{slotLabel(s.start, s.end)}</span>
                  <span className="text-muted">{s.minutes >= 60 ? `${Math.floor(s.minutes / 60)}h${s.minutes % 60 ? ` ${s.minutes % 60}m` : ''}` : `${s.minutes}m`}</span>
                </button>
              </li>
            ))}
          </ul>
        </>
      )}
    </div>
  );
}
