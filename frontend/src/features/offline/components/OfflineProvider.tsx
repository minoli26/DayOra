import { useEffect, type ReactNode } from 'react';
import { api, setOfflineLayer } from '@/lib/api';
import { useAuthStore } from '@/stores/authStore';
import { responses } from '../db';
import { offlineLayer } from '../layer';
import { startPwa } from '../pwa';
import { useOfflineStore } from '../store';
import { refreshPending, syncNow } from '../sync';
import { UpdateBanner } from './UpdateBanner';

// before the first request of any screen
setOfflineLayer(offlineLayer);

const RETRY_MS = 60_000;
const PING_MS = 15_000;

/** Background Sync where it exists: the browser then also wakes a tab that was asleep. */
async function askForBackgroundSync() {
  const reg = await navigator.serviceWorker?.getRegistration();
  await (reg as (ServiceWorkerRegistration & { sync?: { register: (tag: string) => Promise<void> } }) | undefined)?.sync?.register('dayora-sync');
}

/** Any answer tells the offline layer that the server is there again. */
const ping = () => api('/api/health', { anonymous: true }).catch(() => undefined);

/** Watches the connection and sends queued changes as soon as the server can be reached again (E28-03, E28-04). */
export function OfflineProvider({ children }: { children: ReactNode }) {
  const user = useAuthStore((s) => s.user?.id);
  const reachable = useOfflineStore((s) => s.reachable);
  const pending = useOfflineStore((s) => s.pending.filter((c) => !c.error).length);

  useEffect(() => startPwa(), []);

  useEffect(() => {
    const online = () => { useOfflineStore.setState({ online: true }); void ping(); void syncNow(); };
    const offline = () => useOfflineStore.setState({ online: false });
    const visible = () => { if (document.visibilityState === 'visible') void syncNow(); };
    const message = (e: MessageEvent) => { if ((e.data as { type?: string } | null)?.type === 'SYNC') void syncNow(); };
    window.addEventListener('online', online);
    window.addEventListener('offline', offline);
    document.addEventListener('visibilitychange', visible);
    navigator.serviceWorker?.addEventListener('message', message);
    return () => {
      window.removeEventListener('online', online);
      window.removeEventListener('offline', offline);
      document.removeEventListener('visibilitychange', visible);
      navigator.serviceWorker?.removeEventListener('message', message);
    };
  }, []);

  useEffect(() => {
    void refreshPending();
    if (user) void syncNow();
    // logged out: stored answers are private. Unsent entries stay and are sent when the same person logs in again.
    else void responses.clear().catch(() => undefined);
  }, [user]);

  useEffect(() => {
    if (reachable) { void syncNow(); return undefined; }
    const t = window.setInterval(() => void ping(), PING_MS);
    return () => window.clearInterval(t);
  }, [reachable]);

  useEffect(() => {
    if (pending === 0) return undefined;
    void askForBackgroundSync().catch(() => undefined);
    // "online" does not fire when the signal was only weak
    const t = window.setInterval(() => void syncNow(), RETRY_MS);
    return () => window.clearInterval(t);
  }, [pending]);

  return <>{children}<UpdateBanner /></>;
}
