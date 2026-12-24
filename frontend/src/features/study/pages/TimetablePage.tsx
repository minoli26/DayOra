import { useMemo, useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { ChevronLeft, ChevronRight, ExternalLink, Lock, MapPin, Plus } from 'lucide-react';
import { Badge, Button, Card, EmptyState, ErrorBanner, PageHeader, Spinner } from '@/components/ui';
import { formatDate, isoDate } from '@/lib/format';
import { addDays, DAYS, hhmm, mondayOf, SLOT_TYPE_LABEL, studyApi, studyKeys, type ClassItem } from '../api';
import { SlotModal } from '../components/SlotModal';
import { textTint } from '@/lib/tint';

/** E09-03: weekly lecture timetable that repeats through the semester. */
export function TimetablePage() {
  const [monday, setMonday] = useState(() => mondayOf());
  const from = isoDate(monday);
  const to = isoDate(addDays(monday, 6));
  const classes = useQuery({ queryKey: studyKeys.timetable(from, to), queryFn: () => studyApi.timetable(from, to) });
  const modules = useQuery({ queryKey: studyKeys.modules(), queryFn: () => studyApi.modules() });
  const [adding, setAdding] = useState(false);
  const [editing, setEditing] = useState<ClassItem | null>(null);
  const detail = useQuery({ queryKey: studyKeys.module(editing?.moduleId ?? ''), queryFn: () => studyApi.module(editing!.moduleId), enabled: Boolean(editing) });
  const editSlot = detail.data?.slots.find((s) => s.id === editing?.slotId);

  const byDay = useMemo(() => {
    const map = new Map<string, ClassItem[]>();
    (classes.data ?? []).forEach((c) => map.set(c.date, [...(map.get(c.date) ?? []), c]));
    return map;
  }, [classes.data]);
  const today = isoDate();
  const hasModules = (modules.data ?? []).length > 0;

  return (
    <div>
      <PageHeader title="Timetable" description="Your weekly classes. They repeat every week until the semester ends and are marked as fixed time."
                  actions={<Button icon={<Plus className="h-4 w-4" />} disabled={!hasModules} onClick={() => setAdding(true)}>Add class</Button>} />
      <ErrorBanner error={classes.error} />
      <div className="mb-4 flex items-center gap-2">
        <Button variant="secondary" size="icon" aria-label="Previous week" onClick={() => setMonday(addDays(monday, -7))}><ChevronLeft className="h-4 w-4" /></Button>
        <Button variant="secondary" size="sm" onClick={() => setMonday(mondayOf())}>This week</Button>
        <Button variant="secondary" size="icon" aria-label="Next week" onClick={() => setMonday(addDays(monday, 7))}><ChevronRight className="h-4 w-4" /></Button>
        <span className="ml-2 text-sm font-medium">{formatDate(from, { day: 'numeric', month: 'short' })} - {formatDate(to)}</span>
      </div>
      {classes.isLoading ? <Spinner /> : !hasModules ? (
        <EmptyState title="No modules in the active semester" description="Add your modules first, then add their lectures here." />
      ) : (
        <div className="grid gap-3 md:grid-cols-7">
          {DAYS.map((name, i) => {
            const date = isoDate(addDays(monday, i));
            const list = byDay.get(date) ?? [];
            return (
              <Card key={name} className={date === today ? 'ring-2 ring-brand/40' : undefined}>
                <p className="text-sm font-semibold">{name.slice(0, 3)} <span className="font-normal text-muted">{formatDate(date, { day: 'numeric', month: 'short' })}</span></p>
                {list.length === 0 ? <p className="mt-3 text-xs text-muted">Free</p> : (
                  <ul className="mt-3 flex flex-col gap-2">
                    {list.map((c) => (
                      <li key={c.slotId}>
                        <button type="button" onClick={() => setEditing(c)} className="w-full rounded-xl border-l-4 bg-surface-2 p-2 text-left text-xs transition hover:shadow-sm"
                                style={{ borderLeftColor: c.color }} aria-label={`${c.moduleCode} ${SLOT_TYPE_LABEL[c.type]} ${hhmm(c.startTime)}`}>
                          <p className="font-semibold">{hhmm(c.startTime)} - {hhmm(c.endTime)} {c.fixed && <Lock className="inline h-3 w-3 text-muted" aria-label="Fixed" />}</p>
                          <p className="mt-0.5 font-medium" style={textTint(c.color)}>{c.moduleCode}</p>
                          <Badge className="mt-1">{SLOT_TYPE_LABEL[c.type]}</Badge>
                          {c.venue && <p className="mt-1 flex items-center gap-1 text-muted"><MapPin className="h-3 w-3" />{c.venue}</p>}
                          {c.link && <p className="mt-1 flex items-center gap-1 text-brand"><ExternalLink className="h-3 w-3" />Online</p>}
                        </button>
                      </li>
                    ))}
                  </ul>
                )}
              </Card>
            );
          })}
        </div>
      )}
      <SlotModal open={adding} modules={modules.data ?? []} onClose={() => setAdding(false)} />
      <SlotModal open={Boolean(editing && editSlot)} modules={modules.data ?? []} slot={editSlot} onClose={() => setEditing(null)} />
    </div>
  );
}
