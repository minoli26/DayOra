import { useState, type FormEvent } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { Button, ErrorBanner, Input, Modal, Select, Textarea, Toggle } from '@/components/ui';
import { isoDate, isoToLocalInput, localInputToIso } from '@/lib/format';
import { ApiError } from '@/lib/api';
import { calendarApi, type CalendarCategory, type CustomEvent, type CustomEventRequest } from '../api';
import { buildRule, CATEGORY_LABELS, parseRule, WEEKDAYS, type RepeatForm, type Weekday } from '../utils';

interface Props {
  /** Edit this event; otherwise a new one starting at {@link start}. */
  event?: CustomEvent;
  start?: string;
  end?: string;
  allDay?: boolean;
  onClose: () => void;
}

/** Add or edit one of the user's own events, optionally repeating (E18-01). */
export function EventForm({ event, start, end, allDay: initialAllDay, onClose }: Props) {
  const qc = useQueryClient();
  const now = new Date();
  now.setMinutes(0, 0, 0);
  now.setHours(now.getHours() + 1);
  const defaultStart = event?.start ?? start ?? now.toISOString();
  const defaultEnd = event?.end ?? end ?? new Date(new Date(defaultStart).getTime() + 3600_000).toISOString();

  const [title, setTitle] = useState(event?.title ?? '');
  const [allDay, setAllDay] = useState(event?.allDay ?? initialAllDay ?? false);
  const [from, setFrom] = useState(isoToLocalInput(defaultStart));
  const [to, setTo] = useState(isoToLocalInput(defaultEnd));
  const [category, setCategory] = useState<CalendarCategory>(event?.category ?? 'PERSONAL');
  const [location, setLocation] = useState(event?.location ?? '');
  const [notes, setNotes] = useState(event?.notes ?? '');
  const [fixed, setFixed] = useState(event?.fixed ?? false);
  const [repeat, setRepeat] = useState<RepeatForm>(parseRule(event?.recurrence ?? null));

  const save = useMutation({
    mutationFn: (body: CustomEventRequest) => (event ? calendarApi.updateCustom(event.id, body) : calendarApi.createCustom(body)),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['calendar'] });
      onClose();
    },
  });

  const submit = (e: FormEvent) => {
    e.preventDefault();
    const startIso = allDay ? new Date(`${from.slice(0, 10)}T00:00`).toISOString() : localInputToIso(from);
    const endIso = allDay ? new Date(`${to.slice(0, 10)}T00:00`).toISOString() : localInputToIso(to);
    save.mutate({
      title: title.trim(), notes: notes || null, location: location || null, start: startIso, end: endIso, allDay,
      category, color: null, recurrence: buildRule(repeat), fixed,
    });
  };

  const errors = save.error instanceof ApiError ? save.error.fieldMap() : {};
  const toggleDay = (d: Weekday) =>
    setRepeat((r) => ({ ...r, days: r.days.includes(d) ? r.days.filter((x) => x !== d) : [...r.days, d] }));

  return (
    <Modal
      open
      onClose={onClose}
      title={event ? 'Edit event' : 'New event'}
      footer={(
        <>
          <Button variant="secondary" onClick={onClose}>Cancel</Button>
          <Button type="submit" form="calendar-event-form" loading={save.isPending}>Save</Button>
        </>
      )}
    >
      <form id="calendar-event-form" onSubmit={submit} className="space-y-4">
        {save.error && !Object.keys(errors).length && <ErrorBanner error={save.error} />}
        <Input label="Title" value={title} onChange={(e) => setTitle(e.target.value)} required maxLength={120} error={errors.title} />
        <Toggle checked={allDay} onChange={setAllDay} label="All day" />
        <div className="grid gap-3 sm:grid-cols-2">
          <Input label="Starts" type={allDay ? 'date' : 'datetime-local'} value={allDay ? from.slice(0, 10) : from}
            onChange={(e) => setFrom(allDay ? `${e.target.value}T00:00` : e.target.value)} required />
          <Input label="Ends" type={allDay ? 'date' : 'datetime-local'} value={allDay ? to.slice(0, 10) : to}
            onChange={(e) => setTo(allDay ? `${e.target.value}T00:00` : e.target.value)} required error={errors.end} />
        </div>
        <div className="grid gap-3 sm:grid-cols-2">
          <Select label="Category" value={category} onChange={(e) => setCategory(e.target.value as CalendarCategory)}>
            {(Object.keys(CATEGORY_LABELS) as CalendarCategory[]).filter((c) => c !== 'FINANCE').map((c) => (
              <option key={c} value={c}>{CATEGORY_LABELS[c]}</option>
            ))}
          </Select>
          <Select label="Repeats" value={repeat.freq} onChange={(e) => setRepeat((r) => ({ ...r, freq: e.target.value as RepeatForm['freq'] }))}>
            <option value="NONE">Does not repeat</option>
            <option value="DAILY">Daily</option>
            <option value="WEEKLY">Weekly</option>
            <option value="MONTHLY">Monthly</option>
          </Select>
        </div>
        {repeat.freq !== 'NONE' && (
          <fieldset className="space-y-3 rounded-xl border border-border p-3">
            <legend className="px-1 text-xs font-semibold text-muted">Repeat</legend>
            <Input label="Every" type="number" min={1} max={99} value={repeat.interval}
              onChange={(e) => setRepeat((r) => ({ ...r, interval: Math.max(1, Number(e.target.value)) }))} />
            {repeat.freq === 'WEEKLY' && (
              <div className="flex flex-wrap gap-1.5" role="group" aria-label="Days">
                {WEEKDAYS.map((d) => (
                  <button key={d} type="button" aria-pressed={repeat.days.includes(d)} onClick={() => toggleDay(d)}
                    className={`rounded-lg px-2.5 py-1 text-xs font-semibold ${repeat.days.includes(d) ? 'gradient-brand text-brand-fg' : 'bg-surface-2 text-muted'}`}>
                    {d}
                  </button>
                ))}
              </div>
            )}
            <Select label="Ends" value={repeat.ends} onChange={(e) => setRepeat((r) => ({ ...r, ends: e.target.value as RepeatForm['ends'] }))}>
              <option value="never">Never</option>
              <option value="count">After a number of times</option>
              <option value="until">On a date</option>
            </Select>
            {repeat.ends === 'count' && (
              <Input label="Times" type="number" min={1} max={1000} value={repeat.count}
                onChange={(e) => setRepeat((r) => ({ ...r, count: Math.max(1, Number(e.target.value)) }))} />
            )}
            {repeat.ends === 'until' && (
              <Input label="Until" type="date" min={isoDate(new Date(from))} value={repeat.until}
                onChange={(e) => setRepeat((r) => ({ ...r, until: e.target.value }))} />
            )}
          </fieldset>
        )}
        <Input label="Location" value={location} onChange={(e) => setLocation(e.target.value)} maxLength={200} />
        <Textarea label="Notes" value={notes} onChange={(e) => setNotes(e.target.value)} rows={2} maxLength={1000} />
        <Toggle checked={fixed} onChange={setFixed} label="Fixed commitment" description="Ask before moving it on the calendar" />
      </form>
    </Modal>
  );
}
