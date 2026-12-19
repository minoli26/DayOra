import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Link } from 'react-router-dom';
import { ExternalLink, Lock, MapPin, Repeat } from 'lucide-react';
import { slotItems } from '@/app/registry';
import { Badge, Button, ErrorBanner, Modal } from '@/components/ui';
import { calendarApi, type CalendarItem, type CustomEvent } from '../api';
import { CATEGORY_LABELS, describeRule, occurrenceOf, slotLabel, TYPE_LABELS } from '../utils';

/** Where each source can be managed in full. */
const SOURCE_PAGES: Partial<Record<CalendarItem['sourceType'], string>> = {
  LECTURE: '/timetable',
  EXAM: '/assignments',
  ASSIGNMENT: '/assignments',
  STUDY_SESSION: '/study-sessions',
  MEETING: '/schedule',
  SHIFT: '/schedule',
  WORK_TASK: '/tasks',
  PERSONAL_TASK: '/todos',
  ROUTINE: '/routines',
  BILL: '/bills',
  INCOME: '/bills',
};

interface Props {
  item: CalendarItem;
  onEdit: (event: CustomEvent) => void;
  onClose: () => void;
}

/** Details of a calendar item; the user's own events can be edited or deleted here. */
export function EventDetails({ item, onEdit, onClose }: Props) {
  const qc = useQueryClient();
  const custom = item.sourceType === 'CUSTOM';
  const { data: event } = useQuery({
    queryKey: ['calendar', 'custom', item.sourceId],
    queryFn: () => calendarApi.getCustom(item.sourceId),
    enabled: custom,
  });
  const [confirming, setConfirming] = useState(false);
  const remove = useMutation({
    mutationFn: (scope: 'THIS' | 'ALL') => calendarApi.deleteCustom(item.sourceId, scope, occurrenceOf(item.id)),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['calendar'] });
      onClose();
    },
  });
  const page = SOURCE_PAGES[item.sourceType];
  const time = item.allDay
    ? new Date(item.start).toLocaleDateString(undefined, { weekday: 'long', day: 'numeric', month: 'long' })
    : item.start === item.end ? `Due ${slotLabel(item.start, item.end).split(' - ')[0]}` : slotLabel(item.start, item.end);

  return (
    <Modal
      open
      onClose={onClose}
      title={item.title}
      description={time}
      footer={custom ? (
        confirming ? (
          <>
            <Button variant="secondary" onClick={() => setConfirming(false)}>Back</Button>
            {item.recurring && <Button variant="danger" loading={remove.isPending} onClick={() => remove.mutate('THIS')}>Delete this one</Button>}
            <Button variant="danger" loading={remove.isPending} onClick={() => remove.mutate('ALL')}>
              {item.recurring ? 'Delete all' : 'Delete'}
            </Button>
          </>
        ) : (
          <>
            <Button variant="secondary" onClick={() => setConfirming(true)}>Delete</Button>
            <Button disabled={!event} onClick={() => event && onEdit(event)}>Edit</Button>
          </>
        )
      ) : page ? (
        <Link to={page} className="inline-flex h-10 items-center rounded-xl border border-border bg-surface px-4 text-sm font-semibold text-brand hover:bg-surface-2" onClick={onClose}>
          Open {TYPE_LABELS[item.sourceType].toLowerCase()}
        </Link>
      ) : undefined}
    >
      <div className="space-y-3 text-sm">
        {remove.error && <ErrorBanner error={remove.error} />}
        <div className="flex flex-wrap gap-2">
          <Badge>{CATEGORY_LABELS[item.category]}</Badge>
          <Badge>{TYPE_LABELS[item.sourceType]}</Badge>
          {item.fixed && <Badge tone="warning"><Lock className="mr-1 inline h-3 w-3" aria-hidden />Fixed</Badge>}
        </div>
        {item.recurring && (
          <p className="flex items-center gap-2 text-muted">
            <Repeat className="h-4 w-4" aria-hidden />
            {event ? describeRule(event.recurrence) : 'Repeats'}
          </p>
        )}
        {item.location && <p className="flex items-center gap-2"><MapPin className="h-4 w-4 text-muted" aria-hidden />{item.location}</p>}
        {item.link && (
          <a href={item.link} target="_blank" rel="noreferrer" className="flex items-center gap-2 text-brand hover:underline">
            <ExternalLink className="h-4 w-4" aria-hidden />Join link
          </a>
        )}
        {item.detail && <p className="whitespace-pre-line text-muted">{item.detail}</p>}
        {slotItems('calendar.item').map(({ id, component: Extra }) => <Extra key={id} moduleId={item.id} />)}
        {!item.movable && <p className="text-xs text-muted">This item can&apos;t be dragged on the calendar.</p>}
      </div>
    </Modal>
  );
}
