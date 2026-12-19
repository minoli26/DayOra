import { useEffect, useState, type ReactNode } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { Bell, X } from 'lucide-react';
import { API_BASE } from '@/lib/api';
import { useAuthStore } from '@/stores/authStore';
import { notificationApi, type AppNotification } from '../api';
import { applyLiveUpdate } from '../utils';

interface LiveMessage {
  type: string;
  payload: unknown;
}

const socketUrl = () => `${(API_BASE || window.location.origin).replace(/^http/, 'ws')}/ws`;

/**
 * Keeps one authenticated STOMP connection while the user is logged in (E19-07). Updates refresh the data on screen
 * and new notifications show a short toast. Without a connection the app still works; the bell polls every minute.
 */
export function LiveProvider({ children }: { children: ReactNode }) {
  const qc = useQueryClient();
  const loggedIn = useAuthStore((s) => Boolean(s.accessToken));
  const [toast, setToast] = useState<AppNotification | null>(null);

  useEffect(() => {
    if (!loggedIn || import.meta.env.MODE === 'test') return undefined;
    let stopped = false;
    let close = () => {};
    let wasConnected = false;
    void import('@stomp/stompjs').then(({ Client }) => {
      if (stopped) return;
      const client = new Client({
        brokerURL: socketUrl(),
        reconnectDelay: 5000,
        heartbeatIncoming: 20_000,
        heartbeatOutgoing: 20_000,
        beforeConnect: async () => {
          // an expired token is refreshed by any normal request first
          const { expiresAt } = useAuthStore.getState();
          if (expiresAt && expiresAt < Date.now() + 5000) await notificationApi.unreadCount().catch(() => undefined);
          client.connectHeaders = { Authorization: `Bearer ${useAuthStore.getState().accessToken}` };
        },
        onConnect: () => {
          client.subscribe('/user/queue/updates', (frame) => {
            const msg = JSON.parse(frame.body) as LiveMessage;
            applyLiveUpdate(qc, msg.type);
            if (msg.type === 'NOTIFICATION') setToast(msg.payload as AppNotification);
          });
          // anything could have changed while the connection was down
          if (wasConnected) void qc.invalidateQueries();
          wasConnected = true;
        },
      });
      client.activate();
      close = () => void client.deactivate();
    });
    return () => {
      stopped = true;
      close();
    };
  }, [loggedIn, qc]);

  useEffect(() => {
    if (!toast) return undefined;
    const t = window.setTimeout(() => setToast(null), 6000);
    return () => window.clearTimeout(t);
  }, [toast]);

  return (
    <>
      {children}
      <div aria-live="polite" className="fixed bottom-24 right-4 z-50 w-[min(22rem,calc(100vw-2rem))] md:bottom-6">
        {toast && (
          <div className="card flex items-start gap-3 p-4 shadow-lg">
            <Bell className="mt-0.5 h-4 w-4 shrink-0 text-brand" aria-hidden />
            <div className="min-w-0 flex-1">
              <p className="text-sm font-semibold">{toast.title}</p>
              <p className="text-xs text-muted">{toast.message}</p>
            </div>
            <button type="button" aria-label="Dismiss" onClick={() => setToast(null)} className="text-muted hover:text-fg">
              <X className="h-4 w-4" />
            </button>
          </div>
        )}
      </div>
    </>
  );
}
