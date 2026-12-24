import { useMemo } from 'react';
import FullCalendar from '@fullcalendar/react';
import timeGridPlugin from '@fullcalendar/timegrid';
import interactionPlugin from '@fullcalendar/interaction';
import type { DateSelectArg, EventClickArg, EventContentArg, EventDropArg, EventInput } from '@fullcalendar/core';
import { BookOpen, GraduationCap, Lock, MousePointerClick } from 'lucide-react';
import { shortTitle, type PlanBlock, type PlanView } from '../api';
import { solidTint } from '@/lib/tint';

const PLUGINS = [timeGridPlugin, interactionPlugin];
const HOUR_FORMAT = { hour: '2-digit', minute: '2-digit', hour12: false } as const;
const DAY_HEADER = { weekday: 'short', day: 'numeric' } as const;
const FALLBACK = '#10b981';

/**
 * E24-04 the plan on a calendar before it is saved: busy time in grey, proposed blocks dashed, accepted blocks
 * solid. Drag a block to move it (a moved accepted block is locked so re-planning keeps it); click or drag over an
 * empty time to add a block there.
 */
export function WeekPreview({ view, onSelect, onMove, onPick }: {
  view: PlanView;
  onSelect: (block: PlanBlock) => void;
  onMove: (block: PlanBlock, start: Date, revert: () => void) => void;
  onPick: (start: Date, end: Date) => void;
}) {
  // a phone shows three days at a time with arrows; seven columns would be too narrow to read
  const phone = window.matchMedia?.('(max-width: 639px)').matches ?? false;
  const days = phone ? 3 : view.settings.horizonDays;
  const views = useMemo(() => ({ plan: { type: 'timeGrid', duration: { days }, dateIncrement: { days }, dayHeaderFormat: DAY_HEADER } }), [days]);
  const events: EventInput[] = useMemo(() => [
    ...view.busy.map((b, i) => ({ id: `busy-${i}`, title: b.title, start: b.start, end: b.end, editable: false, extendedProps: { busy: true } })),
    ...view.blocks.map((b) => ({ id: b.id, title: b.title, start: b.start, end: b.end, editable: b.status !== 'MISSED', extendedProps: { block: b } })),
  ], [view]);

  return (
    <div className="planner-preview">
      <style>{`
        .planner-preview .fc-timegrid-slot { height: 2.1rem; }
        .planner-preview .planner-busy-box { background-image: repeating-linear-gradient(135deg, transparent 0 6px, rgb(var(--border) / .5) 6px 7px); }
        .planner-preview .fc-highlight { background: rgb(16 185 129 / .18); border-radius: 8px; }
        .planner-preview .fc-timegrid-col.fc-day-today { background: rgb(16 185 129 / .06); }
        .planner-preview .fc-timegrid-slot-lane:hover { background: rgb(16 185 129 / .05); cursor: copy; }
      `}</style>
      <div className="mb-3 flex flex-wrap items-center gap-x-4 gap-y-2 text-xs text-muted">
        <Legend className="border-2 border-dashed border-emerald-500 bg-emerald-500/10" label="Proposed, waiting for you" />
        <Legend className="bg-emerald-600" label="In your calendar" />
        <Legend className="border border-border bg-surface-2" label="Already busy" />
        <Legend className="border border-rose-400 bg-rose-100" label="Missed" />
        <span className="ml-auto inline-flex items-center gap-1.5 rounded-full bg-emerald-500/10 px-2.5 py-1 font-semibold text-emerald-700 dark:text-emerald-300">
          <MousePointerClick className="h-3.5 w-3.5" aria-hidden />Click or drag over an empty time to add study
        </span>
      </div>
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
        eventMinHeight={30}
        slotEventOverlap={false}
        headerToolbar={phone ? { left: 'prev', center: 'title', right: 'next' } : false}
        titleFormat={{ day: 'numeric', month: 'short' }}
        eventDurationEditable={false}
        selectable
        selectMirror
        unselectAuto
        selectOverlap={false}
        selectAllow={(s) => s.start.getTime() > Date.now()}
        select={(s: DateSelectArg) => { onPick(s.start, s.end); s.view.calendar.unselect(); }}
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

function Legend({ className, label }: { className: string; label: string }) {
  return <span className="inline-flex items-center gap-1.5"><span className={`h-3 w-5 rounded ${className}`} aria-hidden />{label}</span>;
}

/**
 * The block draws its own colours: the app-wide calendar style makes FullCalendar's event background transparent.
 * Proposed = dashed outline, in your calendar = solid colour, missed = red and crossed out, busy = grey stripes.
 */
function Content({ arg }: { arg: EventContentArg }) {
  const block = arg.event.extendedProps.block as PlanBlock | undefined;
  if (!block) {
    return (
      <div className="planner-busy-box h-full overflow-hidden rounded-md border border-border bg-surface-2 px-1 py-0.5 text-[11px] leading-tight text-muted">
        <span className="block truncate font-medium">{arg.event.title}</span><span>{arg.timeText}</span>
      </div>
    );
  }
  const color = block.color ?? FALLBACK;
  const style = block.status === 'ACCEPTED'
    ? { background: solidTint(color), borderColor: color, color: '#ffffff' }
    : block.status === 'MISSED'
      ? { background: '#fee2e2', borderColor: '#ef4444', color: '#991b1b' }
      : { background: `${color}1f`, borderColor: color };
  const Icon = block.itemType === 'EXAM' ? GraduationCap : BookOpen;
  return (
    <div style={style}
         className={`flex h-full flex-col overflow-hidden rounded-md px-1.5 py-1 text-[11px] leading-tight shadow-sm ${block.status === 'PROPOSED' ? 'border-2 border-dashed text-fg' : 'border'} ${block.status === 'MISSED' ? 'line-through' : ''}`}>
      <span className="flex items-center gap-1 font-bold">
        {block.locked ? <Lock className="h-3 w-3 shrink-0" aria-label="Locked" /> : <Icon className="h-3 w-3 shrink-0" aria-hidden />}
        <span className="truncate">{block.moduleCode ?? (block.itemType === 'EXAM' ? 'Exam' : 'Study')}</span>
      </span>
      <span className="truncate font-medium">{shortTitle(block.title)}</span>
      <span className="truncate">{arg.timeText}{block.status === 'PROPOSED' ? ' · proposed' : block.status === 'MISSED' ? ' · missed' : ''}</span>
    </div>
  );
}
