import { useState } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import { AlertTriangle, Info, OctagonAlert } from 'lucide-react';
import { cn } from '@/lib/cn';
import { notificationApi, type AppNotification } from '../api';

const ICON = { INFO: Info, WARNING: AlertTriangle, CRITICAL: OctagonAlert };
const TONE = { INFO: 'text-brand', WARNING: 'text-warning', CRITICAL: 'text-danger' };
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
  const Icon = ICON[n.severity];
  const open = () => {
    if (!n.read) read.mutate();
    onOpen?.();
    if (n.link) navigate(n.link);
  };

  return (
    <li className={cn(!n.read && 'bg-brand/5')}>
      <button type="button" onClick={open} className="flex w-full gap-3 px-4 py-3 text-left hover:bg-surface-2">
        <Icon className={cn('mt-0.5 h-4 w-4 shrink-0', TONE[n.severity])} aria-hidden />
        <span className="min-w-0">
          <span className="block text-sm font-medium">{n.title}{!n.read && <span className="sr-only"> (unread)</span>}</span>
          <span className="block text-xs text-muted">{n.message}</span>
          <span className="mt-1 block text-[11px] text-muted">
            {new Date(n.createdAt).toLocaleString('en-GB', { dateStyle: 'medium', timeStyle: 'short' })}
          </span>
        </span>
      </button>
      {n.sourceId && (n.sourceType === 'REMINDER' || n.sourceType === 'ALARM') && (
        <div className="flex flex-wrap items-center gap-2 pb-3 pl-11 text-xs">
          {snoozed ? <span className="text-muted" role="status">Snoozed ({snoozeLabel(snoozed)})</span> : (
            <>
              <span className="text-muted">Snooze:</span>
              {SNOOZE.map((m) => (
                <button key={m} type="button" disabled={snooze.isPending} onClick={() => snooze.mutate(m)}
                  className="rounded-lg border border-border px-2 py-0.5 font-medium hover:border-brand/40">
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
