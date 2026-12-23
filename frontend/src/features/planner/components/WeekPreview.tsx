import { useMemo } from 'react';
import FullCalendar from '@fullcalendar/react';
import timeGridPlugin from '@fullcalendar/timegrid';
import interactionPlugin from '@fullcalendar/interaction';
import type { EventClickArg, EventContentArg, EventDropArg, EventInput } from '@fullcalendar/core';
import { Lock } from 'lucide-react';
import type { PlanBlock, PlanView } from '../api';

const PLUGINS = [timeGridPlugin, interactionPlugin];
const HOUR_FORMAT = { hour: '2-digit', minute: '2-digit', hour12: false } as const;
const DAY_HEADER = { weekday: 'short', day: 'numeric' } as const;
const FALLBACK = '#10b981';

/**
 * E24-04 the plan on a calendar before it is saved: busy time in grey, proposed blocks dashed, accepted blocks
 * solid. Drag a block to move it; a moved accepted block is locked so re-planning keeps it.
 */
export function WeekPreview({ view, onSelect, onMove }: {
  view: PlanView;
  onSelect: (block: PlanBlock) => void;
  onMove: (block: PlanBlock, start: Date, revert: () => void) => void;
}) {
  const days = view.settings.horizonDays;
  const views = useMemo(() => ({ plan: { type: 'timeGrid', duration: { days }, dayHeaderFormat: DAY_HEADER } }), [days]);
  const events: EventInput[] = useMemo(() => [
    ...view.busy.map((b, i) => ({
      id: `busy-${i}`, title: b.title, start: b.start, end: b.end, editable: false, classNames: ['planner-busy'],
      backgroundColor: 'rgb(var(--surface-2))', borderColor: 'rgb(var(--border))', textColor: 'rgb(var(--muted))',
      extendedProps: { busy: true },
    })),
    ...view.blocks.map((b) => {
      const color = b.color ?? FALLBACK;
      return {
        id: b.id, title: b.title, start: b.start, end: b.end,
        editable: b.status !== 'MISSED',
        backgroundColor: b.status === 'ACCEPTED' ? color : b.status === 'MISSED' ? '#fee2e2' : `${color}26`,
        borderColor: b.status === 'MISSED' ? '#ef4444' : color,
        textColor: b.status === 'ACCEPTED' ? '#ffffff' : b.status === 'MISSED' ? '#991b1b' : 'rgb(var(--fg))',
        classNames: [`planner-${b.status.toLowerCase()}`],
        extendedProps: { block: b },
      };
    }),
  ], [view]);

  return (
    <div className="planner-preview">
      <style>{`
        .planner-preview .planner-proposed { border-style: dashed !important; border-width: 2px !important; }
        .planner-preview .planner-missed { text-decoration: line-through; }
        .planner-preview .planner-busy { opacity: .85; }
      `}</style>
      <FullCalendar
        plugins={PLUGINS}
        initialView="plan"
        views={views}
        initialDate={view.from}
        firstDay={1}
        locale="en-gb"
        height="auto"
        nowIndicator
        allDaySlot={false}
        slotMinTime="06:00:00"
        slotMaxTime="24:00:00"
        slotLabelFormat={HOUR_FORMAT}
        eventMinHeight={24}
        slotEventOverlap={false}
        headerToolbar={false}
        eventDurationEditable={false}
        events={events}
        eventContent={(arg) => <Content arg={arg} />}
        eventClick={(arg: EventClickArg) => {
          const block = arg.event.extendedProps.block as PlanBlock | undefined;
          if (block) onSelect(block);
        }}
        eventDrop={(arg: EventDropArg) => {
          const block = arg.event.extendedProps.block as PlanBlock | undefined;
          if (!block || !arg.event.start) { arg.revert(); return; }
          onMove(block, arg.event.start, arg.revert);
        }}
      />
    </div>
  );
}

function Content({ arg }: { arg: EventContentArg }) {
  const block = arg.event.extendedProps.block as PlanBlock | undefined;
  return (
    <div className="flex h-full flex-col overflow-hidden px-1 py-0.5 text-[11px] leading-tight">
      <span className="flex items-center gap-1 font-semibold">
        {block?.locked && <Lock className="h-3 w-3 shrink-0" aria-label="Locked" />}
        <span className="truncate">{arg.event.title}</span>
      </span>
      <span className="opacity-80">{arg.timeText}{block?.status === 'PROPOSED' ? ' · proposed' : block?.status === 'MISSED' ? ' · missed' : ''}</span>
    </div>
  );
}
