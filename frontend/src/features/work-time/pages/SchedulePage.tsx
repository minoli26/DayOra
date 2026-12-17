import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { CalendarDays, ChevronLeft, ChevronRight, ExternalLink, MapPin, Plus, Repeat } from 'lucide-react';
import { Badge, Button, Card, CardHeader, EmptyState, ErrorBanner, PageHeader, Spinner } from '@/components/ui';
import { formatDate, formatTime, isoDate } from '@/lib/format';
import { DAY_NAMES, addDays, hoursText, mondayOf, workTimeApi, type Meeting, type ScheduleItem, type Shift } from '../api';
import { MeetingModal } from '../components/MeetingModal';
import { ShiftModal } from '../components/ShiftModal';

/** E16-01 / E16-02: meetings and recurring shifts for one week. */
export function SchedulePage() {
  const [monday, setMonday] = useState(() => mondayOf(new Date()));
  const from = isoDate(monday);
  const to = isoDate(addDays(monday, 6));
  const schedule = useQuery({ queryKey: ['work-time', 'schedule', from], queryFn: () => workTimeApi.schedule(from, to) });
  const meetings = useQuery({ queryKey: ['work-time', 'meetings', from], queryFn: () => workTimeApi.meetings(from, to) });
  const shifts = useQuery({ queryKey: ['work-time', 'shifts'], queryFn: workTimeApi.shifts });
  const [meeting, setMeeting] = useState<{ m?: Meeting } | null>(null);
  const [shift, setShift] = useState<{ s?: Shift } | null>(null);

  const openItem = (i: ScheduleItem) => {
    if (i.kind === 'MEETING') setMeeting({ m: meetings.data?.find((m) => m.id === i.id) });
    else setShift({ s: shifts.data?.find((s) => s.id === i.id) });
  };
  const days = Array.from({ length: 7 }, (_, i) => addDays(monday, i));
  const items = schedule.data ?? [];

  return (
    <div>
      <PageHeader title="Work schedule" description="Meetings with links and reminders, plus the shifts you work every week."
                  actions={<>
                    <Button variant="secondary" icon={<Repeat className="h-4 w-4" />} onClick={() => setShift({})}>New shift</Button>
                    <Button icon={<Plus className="h-4 w-4" />} onClick={() => setMeeting({})}>New meeting</Button>
                  </>} />
      <div className="mb-4 flex items-center gap-2">
        <Button variant="ghost" size="icon" aria-label="Previous week" onClick={() => setMonday(addDays(monday, -7))}><ChevronLeft className="h-4 w-4" /></Button>
        <span className="font-medium">{formatDate(monday, { day: 'numeric', month: 'short' })} - {formatDate(addDays(monday, 6), { day: 'numeric', month: 'short', year: 'numeric' })}</span>
        <Button variant="ghost" size="icon" aria-label="Next week" onClick={() => setMonday(addDays(monday, 7))}><ChevronRight className="h-4 w-4" /></Button>
        <Button variant="ghost" size="sm" onClick={() => setMonday(mondayOf(new Date()))}>This week</Button>
      </div>
      <ErrorBanner error={schedule.error} />
      {schedule.isLoading ? <Spinner /> : (
        <div className="grid gap-3 md:grid-cols-7">
          {days.map((d, i) => {
            const key = isoDate(d);
            const dayItems = items.filter((x) => isoDate(new Date(x.startsAt)) === key);
            return (
              <section key={key} aria-label={`${DAY_NAMES[i]} ${formatDate(d, { day: 'numeric', month: 'short' })}`} className="flex min-h-32 flex-col gap-2 rounded-2xl border border-border bg-surface-2/40 p-2">
                <h3 className="text-xs font-semibold text-muted">{DAY_NAMES[i]} {d.getDate()}</h3>
                {dayItems.map((x) => (
                  <button key={`${x.kind}-${x.id}-${x.startsAt}`} type="button" onClick={() => openItem(x)}
                          className="rounded-xl border-l-4 bg-surface p-2 text-left text-xs shadow-sm hover:ring-1 hover:ring-brand" style={{ borderLeftColor: x.color }}>
                    <span className="block font-medium">{x.title}</span>
                    <span className="text-muted">{formatTime(x.startsAt)} - {formatTime(x.endsAt)}</span>
                    {x.location && <span className="flex items-center gap-1 text-muted"><MapPin className="h-3 w-3" />{x.location}</span>}
                  </button>
                ))}
              </section>
            );
          })}
        </div>
      )}

      <div className="mt-6 grid gap-4 lg:grid-cols-2">
        <Card className="p-5">
          <CardHeader title="Meetings this week" icon={<CalendarDays className="h-5 w-5" />} />
          {(meetings.data ?? []).length === 0 ? <p className="text-sm text-muted">No meetings this week.</p> : (
            <ul className="flex flex-col gap-2">
              {meetings.data!.map((m) => (
                <li key={m.id} className="flex items-center justify-between gap-2 text-sm">
                  <button type="button" className="text-left hover:text-brand" onClick={() => setMeeting({ m })}>
                    <span className="font-medium">{m.title}</span>
                    <span className="block text-xs text-muted">{formatDate(m.startsAt, { weekday: 'short', day: 'numeric', month: 'short' })} {formatTime(m.startsAt)}{m.reminderMinutes != null ? ` - reminder ${m.reminderMinutes} min before` : ''}</span>
                  </button>
                  {m.link && <a href={m.link} target="_blank" rel="noreferrer" className="inline-flex items-center gap-1 text-brand">Join <ExternalLink className="h-3.5 w-3.5" /></a>}
                </li>
              ))}
            </ul>
          )}
        </Card>
        <Card className="p-5">
          <CardHeader title="Recurring shifts" icon={<Repeat className="h-5 w-5" />} />
          {(shifts.data ?? []).length === 0 ? (
            <EmptyState title="No shifts" description="Add the hours you work each week so DayOra can plan around them." />
          ) : (
            <ul className="flex flex-col gap-2">
              {shifts.data!.map((s) => (
                <li key={s.id}>
                  <button type="button" className="flex w-full items-center justify-between gap-2 text-left text-sm hover:text-brand" onClick={() => setShift({ s })}>
                    <span className="flex items-center gap-2"><span className="h-2.5 w-2.5 rounded-full" style={{ background: s.color }} />
                      <span><span className="font-medium">{s.title}</span>
                        <span className="block text-xs text-muted">{s.days.map((d) => DAY_NAMES[d - 1]).join(', ')} {s.startTime.slice(0, 5)} - {s.endTime.slice(0, 5)}</span></span></span>
                    <span className="flex items-center gap-2">{s.fixed && <Badge>Fixed</Badge>}<span className="text-xs text-muted">{hoursText(s.minutesPerWeek)} / week</span></span>
                  </button>
                </li>
              ))}
            </ul>
          )}
        </Card>
      </div>
      <MeetingModal open={meeting !== null} meeting={meeting?.m} onClose={() => setMeeting(null)} />
      <ShiftModal open={shift !== null} shift={shift?.s} onClose={() => setShift(null)} />
    </div>
  );
}
