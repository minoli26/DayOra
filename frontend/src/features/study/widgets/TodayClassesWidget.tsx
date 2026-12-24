import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { GraduationCap, MapPin } from 'lucide-react';
import { Badge, Card, CardHeader } from '@/components/ui';
import { isoDate } from '@/lib/format';
import { hhmm, SLOT_TYPE_LABEL, studyApi, studyKeys } from '../api';
import { textTint } from '@/lib/tint';

/** Today's lectures on the Today page (E09-03). */
export function TodayClassesWidget() {
  const today = isoDate();
  const { data = [] } = useQuery({ queryKey: studyKeys.timetable(today, today), queryFn: () => studyApi.timetable(today, today) });
  return (
    <Card>
      <CardHeader title="Today's classes" icon={<GraduationCap className="h-5 w-5" />} action={<Link to="/timetable" className="text-sm text-brand">Timetable</Link>} />
      {data.length === 0 ? <p className="text-sm text-muted">No classes today.</p> : (
        <ul className="flex flex-col gap-3">
          {data.map((c) => (
            <li key={c.slotId} className="flex items-start gap-3 text-sm">
              <span className="mt-1 h-8 w-1 rounded-full" style={{ backgroundColor: c.color }} aria-hidden />
              <div className="min-w-0 flex-1">
                <p className="font-medium">{hhmm(c.startTime)} - {hhmm(c.endTime)} <span style={textTint(c.color)}>{c.moduleCode}</span></p>
                <p className="truncate text-xs text-muted">{c.moduleName}{c.venue && <> - <MapPin className="inline h-3 w-3" /> {c.venue}</>}</p>
              </div>
              <Badge>{SLOT_TYPE_LABEL[c.type]}</Badge>
            </li>
          ))}
        </ul>
      )}
    </Card>
  );
}
