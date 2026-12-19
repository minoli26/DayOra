import type { CSSProperties } from 'react';
import type { EventContentArg } from '@fullcalendar/core';
import { Lock, TriangleAlert } from 'lucide-react';
import { cn } from '@/lib/cn';
import { formatTime } from '@/lib/format';
import type { CalendarItem } from '../api';
import { itemColor, splitTitle } from '../utils';

/** One item on the calendar: a light tint of its colour, a solid edge and dark text, so busy days stay readable. */
export function EventContent({ arg, clashing }: { arg: EventContentArg; clashing: boolean }) {
  const item = arg.event.extendedProps.item as CalendarItem | undefined;
  if (!item) return <div className="cal-item" style={{ '--cal': 'rgb(var(--brand))' } as CSSProperties}>{arg.timeText || 'New event'}</div>;
  const start = arg.event.start;
  const end = arg.event.end;
  const deadline = !item.allDay && item.start === item.end;
  const minutes = start && end ? (end.getTime() - start.getTime()) / 60_000 : 0;
  const month = arg.view.type === 'dayGridMonth';
  // A short block has room for one line only: the title matters most
  const oneLine = month || item.allDay || deadline || minutes < 50;
  const time = item.allDay || !start ? '' : deadline ? `Due ${formatTime(start)}` : oneLine || !end ? formatTime(start) : `${formatTime(start)} – ${formatTime(end)}`;
  const { title, kind } = splitTitle(item.title);
  const place = [kind, item.location].filter(Boolean).join(' · ');
  // The place in the grid already tells the time; only a whole-day wide item has room to repeat it
  const showTime = time && (!oneLine || arg.view.type === 'timeGridDay');
  const label = [item.title, time, item.fixed && 'fixed', clashing && 'overlaps another item'].filter(Boolean).join(', ');
  return (
    <div className={cn('cal-item', deadline && 'cal-item-deadline', oneLine && 'cal-item-line')} title={label}
      style={{ '--cal': itemColor(item) } as CSSProperties}>
      <p className={cn('cal-item-title', !oneLine && minutes < 80 && 'line-clamp-2')}>
        {clashing && <TriangleAlert className="mr-1 inline h-3 w-3 text-danger" aria-label="Overlaps another item" />}
        {title}
        {item.fixed && !month && <Lock className="ml-1 inline h-2.5 w-2.5 opacity-60" aria-label="Fixed time" />}
      </p>
      {showTime && <p className="cal-item-time">{time}</p>}
      {!oneLine && minutes >= 80 && place && <p className="cal-item-time">{place}</p>}
    </div>
  );
}
