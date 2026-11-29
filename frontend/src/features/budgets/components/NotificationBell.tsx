import { useEffect, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { AlertTriangle, Bell, CheckCheck, Info, OctagonAlert } from 'lucide-react';
import { cn } from '@/lib/cn';
import { budgetApi, type AppNotification } from '../api';

const ICON = { INFO: Info, WARNING: AlertTriangle, CRITICAL: OctagonAlert };
const TONE = { INFO: 'text-brand', WARNING: 'text-warning', CRITICAL: 'text-danger' };

/** In-app alerts (budget thresholds, bill reminders). The full notification centre comes in Sprint 3 (E19-02). */
export function NotificationBell() {
  const qc = useQueryClient();
  const navigate = useNavigate();
  const [open, setOpen] = useState(false);
  const ref = useRef<HTMLDivElement>(null);
  const { data: count } = useQuery({ queryKey: ['notifications', 'count'], queryFn: budgetApi.unreadCount, refetchInterval: 60_000 });
  const { data: list = [] } = useQuery({ queryKey: ['notifications', 'list'], queryFn: () => budgetApi.notifications(), enabled: open });

  const refresh = () => qc.invalidateQueries({ queryKey: ['notifications'] });
  const readAll = useMutation({ mutationFn: budgetApi.markAllRead, onSuccess: refresh });
  const readOne = useMutation({ mutationFn: (id: string) => budgetApi.markRead(id), onSuccess: refresh });

  useEffect(() => {
    const close = (e: MouseEvent) => ref.current && !ref.current.contains(e.target as Node) && setOpen(false);
    document.addEventListener('mousedown', close);
    return () => document.removeEventListener('mousedown', close);
  }, []);

  const unread = count?.count ?? 0;
  const openItem = (n: AppNotification) => {
    if (!n.read) readOne.mutate(n.id);
    setOpen(false);
    if (n.link) navigate(n.link);
  };

  return (
    <div className="relative" ref={ref}>
      <button type="button" onClick={() => setOpen(!open)} aria-label={`Notifications${unread ? `, ${unread} unread` : ''}`}
              aria-expanded={open} className="relative inline-flex h-10 w-10 items-center justify-center rounded-xl text-muted hover:bg-surface-2 hover:text-fg">
        <Bell className="h-5 w-5" />
        {unread > 0 && (
          <span className="absolute right-1.5 top-1.5 min-w-[18px] rounded-full bg-danger px-1 text-center text-[11px] font-semibold leading-[18px] text-white">
            {unread > 9 ? '9+' : unread}
          </span>
        )}
      </button>
      {open && (
        <div className="card absolute right-0 top-12 z-40 w-[min(22rem,calc(100vw-2rem))] p-0">
          <div className="flex items-center justify-between border-b border-border px-4 py-3">
            <p className="font-semibold">Notifications</p>
            {unread > 0 && (
              <button type="button" onClick={() => readAll.mutate()} className="flex items-center gap-1 text-xs text-brand">
                <CheckCheck className="h-3.5 w-3.5" /> Mark all read
              </button>
            )}
          </div>
          <ul className="max-h-96 divide-y divide-border overflow-y-auto">
            {list.length === 0 && <li className="px-4 py-6 text-center text-sm text-muted">You are all caught up.</li>}
            {list.map((n) => {
              const Icon = ICON[n.severity];
              return (
                <li key={n.id}>
                  <button type="button" onClick={() => openItem(n)}
                          className={cn('flex w-full gap-3 px-4 py-3 text-left hover:bg-surface-2', !n.read && 'bg-brand/5')}>
                    <Icon className={cn('mt-0.5 h-4 w-4 shrink-0', TONE[n.severity])} />
                    <span className="min-w-0">
                      <span className="block text-sm font-medium">{n.title}</span>
                      <span className="block text-xs text-muted">{n.message}</span>
                      <span className="mt-1 block text-[11px] text-muted">{new Date(n.createdAt).toLocaleString('en-GB', { dateStyle: 'medium', timeStyle: 'short' })}</span>
                    </span>
                  </button>
                </li>
              );
            })}
          </ul>
        </div>
      )}
    </div>
  );
}
