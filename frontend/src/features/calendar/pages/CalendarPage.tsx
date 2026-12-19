import { useMemo, useRef, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import FullCalendar from '@fullcalendar/react';
import dayGridPlugin from '@fullcalendar/daygrid';
import timeGridPlugin from '@fullcalendar/timegrid';
import interactionPlugin, { type EventResizeDoneArg } from '@fullcalendar/interaction';
import type { DateSelectArg, DatesSetArg, EventClickArg, EventDropArg } from '@fullcalendar/core';
import { CalendarDays, ChevronLeft, ChevronRight, Coffee, MousePointerClick, Move, Plus, X } from 'lucide-react';
import { Button, Card, CardHeader, ErrorBanner, PageHeader, Segmented } from '@/components/ui';
import { isoDate } from '@/lib/format';
import { ApiError } from '@/lib/api';
import { calendarApi, type CalendarItem, type CalendarPreferences, type CalendarView, type CustomEvent, type MoveScope } from '../api';
import { toEventInput, visibleHours } from '../utils';
import { ClashBanner } from '../components/ClashBanner';
import { EventContent } from '../components/EventContent';
import { EventForm } from '../components/EventForm';
import { EventDetails } from '../components/EventDetails';
import { FilterPanel } from '../components/FilterPanel';
import { FreeTimePanel } from '../components/FreeTimePanel';
import { MoveDialog, type PendingMove } from '../components/MoveDialog';

const VIEWS: { value: CalendarView; label: string }[] = [
  { value: 'timeGridDay', label: 'Day' }, { value: 'timeGridWeek', label: 'Week' }, { value: 'dayGridMonth', label: 'Month' },
];
// Constants, because FullCalendar starts again when it gets new option objects
const PLUGINS = [timeGridPlugin, dayGridPlugin, interactionPlugin];
const HOUR_FORMAT = { hour: '2-digit', minute: '2-digit', hour12: false } as const;
const VIEW_OPTIONS = {
  timeGridWeek: { dayHeaderFormat: { weekday: 'short', day: 'numeric' } },
  timeGridDay: { dayHeaders: false, titleFormat: { weekday: 'long', day: 'numeric', month: 'long' } },
} as const;
const GUIDE = [
  { icon: CalendarDays, title: 'Everything in one place', text: 'Classes, work, personal plans and bills. Each colour is one area of your life.' },
  { icon: MousePointerClick, title: 'Click to add or open', text: 'Click an empty time to plan something, or an item to see its details.' },
  { icon: Move, title: 'Drag to move', text: 'Drag an item to another time. DayOra tells you when two things overlap.' },
];
/** Seven columns do not fit on a phone, so it starts with one day. The saved view stays as chosen on the computer. */
const isPhone = () => window.matchMedia?.('(max-width: 639px)').matches ?? false;

type FormState = { event?: CustomEvent; start?: string; end?: string; allDay?: boolean } | null;

/** E18 - one calendar for classes, work, personal life and money, with drag-and-drop and conflict warnings. */
export function CalendarPage() {
  const qc = useQueryClient();
  const [params] = useSearchParams();
  const calendarRef = useRef<FullCalendar>(null);
  const [range, setRange] = useState<{ from: string; to: string } | null>(null);
  const [selected, setSelected] = useState<CalendarItem | null>(null);
  const [form, setForm] = useState<FormState>(null);
  const [pending, setPending] = useState<(PendingMove & { revert: () => void }) | null>(null);
  const [showFree, setShowFree] = useState(params.get('free') === '1'); // opened from an insight
  const [shown, setShown] = useState<{ title: string; view: CalendarView; isToday: boolean } | null>(null);
  const [phone] = useState(isPhone);
  const [error, setError] = useState<unknown>(null);

  const { data: prefs } = useQuery({ queryKey: ['calendar', 'preferences'], queryFn: calendarApi.preferences });
  const { data: allItems = [], isFetching, error: loadError } = useQuery({
    queryKey: ['calendar', 'events', range?.from, range?.to],
    queryFn: () => calendarApi.events(range!.from, range!.to, false),
    enabled: Boolean(range),
  });
  const { data: clashes = [] } = useQuery({
    queryKey: ['calendar', 'conflicts', range?.from, range?.to],
    queryFn: () => calendarApi.conflicts(range!.from, range!.to),
    enabled: Boolean(range),
  });

  const hiddenTypes = useMemo(() => prefs?.hiddenTypes ?? [], [prefs]);
  const hiddenModules = useMemo(() => prefs?.hiddenModules ?? [], [prefs]);
  const items = useMemo(
    () => allItems.filter((i) => !hiddenTypes.includes(i.sourceType) && !(i.moduleId && hiddenModules.includes(i.moduleId))),
    [allItems, hiddenTypes, hiddenModules],
  );

  const hours = useMemo(() => visibleHours(items), [items]);
  const clashing = useMemo(() => new Set(clashes.flatMap((c) => [c.first.id, c.second.id])), [clashes]);

  const savePrefs = useMutation({
    mutationFn: (body: Partial<CalendarPreferences>) => calendarApi.savePreferences(body),
    onMutate: (body) => qc.setQueryData<CalendarPreferences>(['calendar', 'preferences'], (old) => ({
      hiddenTypes: [], hiddenModules: [], defaultView: 'timeGridWeek', ...old, ...body,
    })),
    onSettled: () => qc.invalidateQueries({ queryKey: ['calendar', 'preferences'] }),
  });

  const move = useMutation({
    mutationFn: (args: { item: CalendarItem; start: string; end: string; scope: MoveScope; confirmFixed: boolean }) =>
      calendarApi.move({ eventId: args.item.id, originalStart: args.item.start, start: args.start, end: args.end,
        scope: args.scope, confirmFixed: args.confirmFixed }),
    onSuccess: () => {
      setPending(null);
      qc.invalidateQueries({ queryKey: ['calendar'] });
    },
  });

  const onDates = (arg: DatesSetArg) => {
    const end = new Date(arg.end);
    end.setDate(end.getDate() - 1);
    setRange({ from: isoDate(arg.start), to: isoDate(end) });
    const view = arg.view.type as CalendarView;
    const today = new Date();
    setShown({ title: arg.view.title, view, isToday: arg.view.currentStart <= today && today < arg.view.currentEnd });
    if (!phone && prefs && view !== prefs.defaultView) savePrefs.mutate({ defaultView: view });
  };

  /** Drag or resize: ask first when the item repeats, is fixed, or would clash; otherwise move straight away. */
  const onChange = async (arg: EventDropArg | EventResizeDoneArg) => {
    const item = arg.event.extendedProps.item as CalendarItem;
    const start = arg.event.start!.toISOString();
    const end = (arg.event.end ?? new Date(arg.event.start!.getTime() + (new Date(item.end).getTime() - new Date(item.start).getTime()))).toISOString();
    setError(null);
    let check = null;
    try {
      check = item.blocking && end > start ? await calendarApi.check({ start, end, ignoreId: item.id }) : null;
    } catch {
      check = null;
    }
    if (item.recurring || item.fixed || check?.conflict) {
      setPending({ item, start, end, check, revert: arg.revert });
      return;
    }
    move.mutate({ item, start, end, scope: 'THIS', confirmFixed: false }, {
      onError: (e) => { arg.revert(); setError(e); },
    });
  };

  const onSelect = (arg: DateSelectArg) => {
    setForm({ start: arg.start.toISOString(), end: arg.end.toISOString(), allDay: arg.allDay });
    arg.view.calendar.unselect();
  };

  const goTo = (iso: string) => calendar()?.gotoDate(iso);
  const calendar = () => calendarRef.current?.getApi();
  const initialDate = params.get('date') ?? undefined;

  return (
    <div className="space-y-6">
      <PageHeader
        title="Calendar"
        description="Your whole week at a glance: what is planned, what overlaps and when you are free."
        guide={GUIDE}
        actions={(
          <>
            <Button variant="secondary" icon={<Coffee className="h-4 w-4" />} onClick={() => setShowFree((s) => !s)} aria-expanded={showFree}>
              Find free time
            </Button>
            <Button icon={<Plus className="h-4 w-4" />} onClick={() => setForm({})}>New event</Button>
          </>
        )}
      />
      {(error || loadError) && <ErrorBanner error={error ?? loadError} />}
      <ClashBanner clashes={clashes} onOpen={(item) => { goTo(item.start); setSelected(item); }} />
      {showFree && range && (
        <Card>
          <CardHeader title="Your free time" subtitle="Inside your waking hours, in the days shown below. Click a time to plan something."
            icon={<Coffee className="h-5 w-5" />}
            action={<Button variant="ghost" size="icon" aria-label="Close free time" onClick={() => setShowFree(false)}><X className="h-4 w-4" /></Button>} />
          <FreeTimePanel from={range.from} to={range.to} onPick={(slot) => setForm(slot)} />
        </Card>
      )}
      <FilterPanel hiddenTypes={hiddenTypes} hiddenModules={hiddenModules} items={allItems} onChange={(next) => savePrefs.mutate(next)} />

      <Card className={isFetching ? 'opacity-90' : undefined}>
        <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-1">
            <Button variant="ghost" size="icon" aria-label="Previous" onClick={() => calendar()?.prev()}><ChevronLeft className="h-5 w-5" /></Button>
            <Button variant="ghost" size="icon" aria-label="Next" onClick={() => calendar()?.next()}><ChevronRight className="h-5 w-5" /></Button>
            <h2 className="ml-1 text-lg font-bold tracking-tight sm:text-xl" aria-live="polite">{shown?.title}</h2>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            <Button variant="secondary" size="sm" disabled={shown?.isToday} onClick={() => calendar()?.today()}>Today</Button>
            <Segmented label="Calendar view" value={shown?.view ?? 'timeGridWeek'} onChange={(v) => calendar()?.changeView(v)} options={VIEWS} />
          </div>
        </div>
        {prefs && (
          <FullCalendar
            ref={calendarRef}
            plugins={PLUGINS}
            initialView={phone && prefs.defaultView === 'timeGridWeek' ? 'timeGridDay' : prefs.defaultView}
            initialDate={initialDate}
            firstDay={1}
            locale="en-gb"
            height="auto"
            nowIndicator
            selectable
            selectMirror
            editable
            eventDurationEditable
            slotMinTime={hours.min}
            slotMaxTime={hours.max}
            slotLabelFormat={HOUR_FORMAT}
            nextDayThreshold="06:00:00"
            eventMinHeight={26}
            slotEventOverlap={false}
            allDayText="All day"
            dayMaxEvents={3}
            headerToolbar={false}
            views={VIEW_OPTIONS}
            events={items.map(toEventInput)}
            eventContent={(arg) => <EventContent arg={arg} clashing={clashing.has(arg.event.id)} />}
            datesSet={onDates}
            eventClick={(arg: EventClickArg) => setSelected(arg.event.extendedProps.item as CalendarItem)}
            eventDrop={onChange}
            eventResize={onChange}
            select={onSelect}
          />
        )}
      </Card>

      {selected && (
        <EventDetails item={selected} onClose={() => setSelected(null)}
          onEdit={(event) => { setSelected(null); setForm({ event }); }} />
      )}
      {form && <EventForm {...form} onClose={() => setForm(null)} />}
      {pending && (
        <MoveDialog
          move={pending}
          saving={move.isPending}
          error={move.error instanceof ApiError && move.error.code === 'FIXED_ITEM' ? null : move.error}
          onCancel={() => { pending.revert(); setPending(null); move.reset(); }}
          onConfirm={(choice) => move.mutate({ item: pending.item, ...choice })}
        />
      )}
    </div>
  );
}
