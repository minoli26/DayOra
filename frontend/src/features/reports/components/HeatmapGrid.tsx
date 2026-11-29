import { Fragment } from 'react';
import { formatLKR } from '@/lib/format';
import type { Heatmap } from '../api';
import { heatColor, WEEKDAYS } from '../utils';

/** 7 x 24 grid of spending by day of week and hour (E07-04). Each cell has a text tooltip for screen readers. */
export function HeatmapGrid({ data }: { data: Heatmap }) {
  const cell = (d: number, h: number) => data.cells.find((c) => c.dayOfWeek === d && c.hour === h);
  return (
    <div className="overflow-x-auto">
      <div className="grid min-w-[640px] gap-[3px]" style={{ gridTemplateColumns: '36px repeat(24, minmax(0, 1fr))' }} role="grid" aria-label="Spending heatmap">
        <span />
        {Array.from({ length: 24 }, (_, h) => (
          <span key={h} className="text-center text-[10px] text-muted">{h % 3 === 0 ? h : ''}</span>
        ))}
        {WEEKDAYS.map((day, i) => (
          <Fragment key={day}>
            <span className="self-center text-xs text-muted">{day}</span>
            {Array.from({ length: 24 }, (_, h) => {
              const c = cell(i + 1, h);
              const label = `${day} ${String(h).padStart(2, '0')}:00 - ${formatLKR(c?.amount ?? 0)} (${c?.count ?? 0} expenses)`;
              return (
                <span key={h} role="gridcell" title={label} aria-label={label}
                      className="aspect-square rounded-[4px]" style={{ backgroundColor: heatColor(Number(c?.amount ?? 0), Number(data.max)) }} />
              );
            })}
          </Fragment>
        ))}
      </div>
      <div className="mt-3 flex items-center gap-2 text-xs text-muted">
        Less
        {[0.18, 0.35, 0.55, 0.75, 1].map((a) => <span key={a} className="h-3 w-3 rounded-[3px]" style={{ backgroundColor: `rgb(var(--brand) / ${a})` }} />)}
        More
      </div>
    </div>
  );
}
