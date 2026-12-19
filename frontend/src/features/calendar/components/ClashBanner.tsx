import { useState } from 'react';
import { TriangleAlert } from 'lucide-react';
import { formatDate, formatTime } from '@/lib/format';
import type { CalendarItem, Clash } from '../api';
import { groupClashes, splitTitle } from '../utils';

const SHOWN = 2;

/** Overlapping items of the visible days in plain words. A click opens the second item, so it can be moved. */
export function ClashBanner({ clashes, onOpen }: { clashes: Clash[]; onOpen: (item: CalendarItem) => void }) {
  const [all, setAll] = useState(false);
  const groups = groupClashes(clashes);
  if (groups.length === 0) return null;
  return (
    <section role="status" className="rounded-2xl border border-warning/30 bg-warning/5 p-4">
      <div className="flex flex-wrap items-center gap-x-2 gap-y-1">
        <TriangleAlert className="h-5 w-5 text-warning" aria-hidden />
        <p className="font-semibold">{groups.length === 1 ? 'Two plans overlap' : `${groups.length} overlaps to sort out`}</p>
        <p className="text-sm text-muted">Click one to see it or move it.</p>
      </div>
      <ul className="mt-3 grid gap-2 sm:grid-cols-2">
        {(all ? groups : groups.slice(0, SHOWN)).map((c) => (
          <li key={c.first.id + c.second.id}>
            <button type="button" onClick={() => onOpen(c.second)}
              className="flex h-full w-full items-center gap-3 rounded-xl border border-border bg-surface p-3 text-left text-sm transition hover:border-warning/50 hover:shadow-sm">
              <span className="w-14 shrink-0 text-center text-xs text-muted">
                <b className="block text-sm text-fg">{formatTime(c.second.start)}</b>
                {formatDate(c.second.start, { weekday: 'short', day: 'numeric' })}
              </span>
              <span className="min-w-0">
                <b className="block truncate font-semibold">{splitTitle(c.second.title).title}</b>
                <span className="block truncate text-xs text-muted">at the same time as {splitTitle(c.first.title).title}{c.times > 1 && `, ${c.times} times`}</span>
              </span>
            </button>
          </li>
        ))}
      </ul>
      {groups.length > SHOWN && (
        <button type="button" onClick={() => setAll(!all)} className="mt-2 text-sm font-semibold text-brand hover:underline">
          {all ? 'Show fewer' : `Show all ${groups.length}`}
        </button>
      )}
    </section>
  );
}
