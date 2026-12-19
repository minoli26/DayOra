import { useState } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import { AlarmClock, AlertTriangle, BellRing, CalendarClock, OctagonAlert } from 'lucide-react';
import { cn } from '@/lib/cn';
import { formatDate, formatTime, isoDate } from '@/lib/format';
import { agoLabel } from '../utils';
import { notificationApi, type AppNotification } from '../api';

const ICON = { INFO: BellRing, WARNING: AlertTriangle, CRITICAL: OctagonAlert };
const SOURCE_ICON: Record<string, typeof BellRing> = { ALARM: AlarmClock, REMINDER: CalendarClock };
const TONE = { INFO: 'bg-brand/10 text-brand', WARNING: 'bg-warning/10 text-warning', CRITICAL: 'bg-danger/10 text-danger' };
const SNOOZE = [10, 60, 1440];
const snoozeLabel = (m: number) => (m < 60 ? `${m} min` : m < 1440 ? `${m / 60} h` : 'tomorrow');

/** One notification: opens the related item, marks itself read, and can be snoozed if it is a reminder or alarm. */
export function NotificationItem({ n, onOpen }: { n: AppNotification; onOpen?: () => void }) {
  const qc = useQueryClient();
  const navigate = useNavigate();
  const [snoozed, setSnoozed] = useState<number | null>(null);
  const refresh = () => qc.invalidateQueries({ queryKey: ['notifications'] });
  const read = useMutation({ mutationFn: () => notificationApi.markRead(n.id), onSuccess: refresh });
  const snooze = useMutation({
    mutationFn: async (minutes: number) => {
      if (n.sourceType === 'ALARM') await notificationApi.snoozeAlarm(n.sourceId!, minutes);
      else await notificationApi.snoozeReminder(n.sourceId!, minutes);
      await notificationApi.markRead(n.id);
    },
    onSuccess: (_, minutes) => { setSnoozed(minutes); void refresh(); },
  });
  const Icon = (n.severity === 'INFO' && SOURCE_ICON[n.sourceType ?? '']) || ICON[n.severity];
  const recent = isoDate(new Date(n.createdAt)) === isoDate();
  const open = () => {
    if (!n.read) read.mutate();
    onOpen?.();
    if (n.link) navigate(n.link);
  };

  return (
    <li className={cn(!n.read && 'bg-brand/5')}>
      <button type="button" onClick={open} className="flex w-full gap-3 px-4 py-3 text-left hover:bg-surface-2">
        <span className={cn('flex h-10 w-10 shrink-0 items-center justify-center rounded-xl', TONE[n.severity])}><Icon className="h-5 w-5" aria-hidden /></span>
        <span className="min-w-0 flex-1">
          <span className={cn('block text-sm', n.read ? 'font-medium' : 'font-bold')}>{n.title}{!n.read && <span className="sr-only"> (unread)</span>}</span>
          <span className="mt-0.5 block text-sm text-muted">{n.message}</span>
          <time dateTime={n.createdAt} className="mt-1 block text-xs text-muted">
            {recent ? agoLabel(n.createdAt) : `${formatDate(n.createdAt, { day: 'numeric', month: 'short' })}, ${formatTime(n.createdAt)}`}
          </time>
        </span>
        {!n.read && <span className="mt-1.5 h-2.5 w-2.5 shrink-0 rounded-full bg-brand" aria-hidden />}
      </button>
      {n.sourceId && (n.sourceType === 'REMINDER' || n.sourceType === 'ALARM') && (
        <div className="flex flex-wrap items-center gap-2 pb-3 pl-[4.25rem] pr-4 text-xs">
          {snoozed ? <span className="text-muted" role="status">Snoozed ({snoozeLabel(snoozed)})</span> : (
            <>
              <span className="text-muted">Remind me again:</span>
              {SNOOZE.map((m) => (
                <button key={m} type="button" disabled={snooze.isPending} onClick={() => snooze.mutate(m)}
                  className="rounded-full border border-border bg-surface px-3 py-1 font-semibold hover:border-brand/40 hover:text-brand">
                  {snoozeLabel(m)}
                </button>
              ))}
              {snooze.isError && <span className="text-danger" role="alert">Could not snooze</span>}
            </>
          )}
        </div>
      )}
    </li>
  );
}
