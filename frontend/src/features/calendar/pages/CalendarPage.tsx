import { useMemo, useRef, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import FullCalendar from '@fullcalendar/react';
import dayGridPlugin from '@fullcalendar/daygrid';
import timeGridPlugin from '@fullcalendar/timegrid';
import interactionPlugin, { type EventResizeDoneArg } from '@fullcalendar/interaction';
import type { DateSelectArg, DatesSetArg, EventClickArg, EventDropArg } from '@fullcalendar/core';
import { AlertTriangle, Filter, Plus } from 'lucide-react';
import { Button, Card, CardHeader, ErrorBanner, PageHeader } from '@/components/ui';
import { isoDate } from '@/lib/format';
import { ApiError } from '@/lib/api';
import { calendarApi, type CalendarItem, type CalendarPreferences, type CustomEvent, type MoveScope } from '../api';
import { toEventInput } from '../utils';
import { EventForm } from '../components/EventForm';
import { EventDetails } from '../components/EventDetails';
import { FilterPanel } from '../components/FilterPanel';
import { FreeTimePanel } from '../components/FreeTimePanel';
import { MoveDialog, type PendingMove } from '../components/MoveDialog';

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
  const [showFilters, setShowFilters] = useState(params.get('free') === '1'); // opened from an insight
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
    const view = arg.view.type as CalendarPreferences['defaultView'];
    if (prefs && view !== prefs.defaultView) savePrefs.mutate({ defaultView: view });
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

  const goTo = (iso: string) => calendarRef.current?.getApi().gotoDate(iso);
  const initialDate = params.get('date') ?? undefined;

  return (
    <div className="space-y-6">
      <PageHeader
        title="Calendar"
        description="Classes, work, personal plans and bills in one place. Drag to reschedule."
        actions={(
          <>
            <Button variant="secondary" icon={<Filter className="h-4 w-4" />} onClick={() => setShowFilters((s) => !s)}
              aria-expanded={showFilters} className="lg:hidden">
              Filters
            </Button>
            <Button icon={<Plus className="h-4 w-4" />} onClick={() => setForm({})}>New event</Button>
          </>
        )}
      />
      {(error || loadError) && <ErrorBanner error={error ?? loadError} />}
      {clashes.length > 0 && (
        <div role="status" className="flex flex-wrap items-center gap-2 rounded-xl border border-warning/40 bg-warning/10 px-4 py-3 text-sm">
          <AlertTriangle className="h-4 w-4 text-warning" aria-hidden />
          <span className="font-semibold">{clashes.length} clash{clashes.length > 1 ? 'es' : ''} in view:</span>
          {clashes.slice(0, 3).map((c) => (
            <button key={c.first.id + c.second.id} type="button" className="underline decoration-dotted"
              onClick={() => { goTo(c.second.start); setSelected(c.second); }}>
              {c.first.title} / {c.second.title}
            </button>
          ))}
        </div>
      )}
      <div className="grid gap-6 lg:grid-cols-[1fr_260px]">
        <Card className={isFetching ? 'opacity-90' : undefined}>
          {prefs && (
            <FullCalendar
              ref={calendarRef}
              plugins={[timeGridPlugin, dayGridPlugin, interactionPlugin]}
              initialView={prefs.defaultView}
              initialDate={initialDate}
              firstDay={1}
              height="auto"
              nowIndicator
              selectable
              selectMirror
              editable
              eventDurationEditable
              slotMinTime="05:00:00"
              scrollTime="07:00:00"
              dayMaxEvents={4}
              headerToolbar={{ left: 'prev,next today', center: 'title', right: 'timeGridDay,timeGridWeek,dayGridMonth' }}
              buttonText={{ today: 'Today', day: 'Day', week: 'Week', month: 'Month' }}
              events={items.map(toEventInput)}
              datesSet={onDates}
              eventClick={(arg: EventClickArg) => setSelected(arg.event.extendedProps.item as CalendarItem)}
              eventDrop={onChange}
              eventResize={onChange}
              select={onSelect}
            />
          )}
        </Card>
        <aside className={`${showFilters ? 'block' : 'hidden'} space-y-6 lg:block`}>
          <Card>
            <CardHeader title="Show" />
            <FilterPanel hiddenTypes={hiddenTypes} hiddenModules={hiddenModules} items={allItems}
              onChange={(next) => savePrefs.mutate(next)} />
          </Card>
          {range && (
            <Card>
              <CardHeader title="Free time" subtitle="Inside your waking hours" />
              <FreeTimePanel from={range.from} to={range.to} onPick={(slot) => setForm(slot)} />
            </Card>
          )}
        </aside>
      </div>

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
