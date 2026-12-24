import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Bell, CheckCheck } from 'lucide-react';
import { notificationApi } from '../api';
import { NotificationItem } from './NotificationItem';

/** Unread badge and the latest notifications in the top bar (E19-02). */
export function NotificationBell() {
  const qc = useQueryClient();
  const [open, setOpen] = useState(false);
  const ref = useRef<HTMLDivElement>(null);
  const { data: count } = useQuery({ queryKey: ['notifications', 'count'], queryFn: notificationApi.unreadCount, refetchInterval: 60_000 });
  const { data: list = [] } = useQuery({ queryKey: ['notifications', 'list'], queryFn: () => notificationApi.list(), enabled: open });
  const readAll = useMutation({
    mutationFn: notificationApi.markAllRead,
    onSuccess: () => qc.invalidateQueries({ queryKey: ['notifications'] }),
  });

  useEffect(() => {
    const click = (e: MouseEvent) => ref.current && !ref.current.contains(e.target as Node) && setOpen(false);
    const key = (e: KeyboardEvent) => e.key === 'Escape' && setOpen(false);
    document.addEventListener('mousedown', click);
    document.addEventListener('keydown', key);
    return () => {
      document.removeEventListener('mousedown', click);
      document.removeEventListener('keydown', key);
    };
  }, []);

  const unread = count?.count ?? 0;
  return (
    <div className="relative" ref={ref}>
      <button type="button" onClick={() => setOpen(!open)} aria-label={`Notifications${unread ? `, ${unread} unread` : ''}`}
        aria-expanded={open} className="relative inline-flex h-10 w-10 items-center justify-center rounded-xl text-muted hover:bg-surface-2 hover:text-fg">
        <Bell className="h-5 w-5" />
        {unread > 0 && (
          <span className="absolute right-1.5 top-1.5 min-w-[18px] rounded-full bg-danger px-1 text-center text-[11px] font-semibold leading-[18px] text-white dark:text-slate-950">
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
            {list.map((n) => <NotificationItem key={n.id} n={n} onOpen={() => setOpen(false)} />)}
          </ul>
          <Link to="/notifications" onClick={() => setOpen(false)}
            className="block border-t border-border px-4 py-3 text-center text-sm font-semibold text-brand hover:bg-surface-2">
            See all
          </Link>
        </div>
      )}
    </div>
  );
}
