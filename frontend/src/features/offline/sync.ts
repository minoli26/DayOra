import { api } from '@/lib/api';
import { formatLKR } from '@/lib/format';
import { invalidateFinance } from '@/lib/queryClient';
import { useAuthStore } from '@/stores/authStore';
import { queue, type QueuedChange } from './db';
import { useOfflineStore, type SyncNotice } from './store';
import { uuid } from './uuid';

export type Outcome = 'APPLIED' | 'REPLACED_NEWER' | 'KEPT_SERVER' | 'GONE' | 'REJECTED';

interface SyncResult {
  clientId: string;
  outcome: Outcome;
  transactionId: string | null;
  message: string | null;
}

const BATCH = 50;

export function changeText(c: QueuedChange): string {
  const t = c.transaction;
  const label = t?.merchant || t?.note;
  const what = t ? `${formatLKR(t.amount)}${label ? ` (${label})` : ''}` : 'a transaction';
  return { CREATE: `Add ${what}`, UPDATE: `Change to ${what}`, DELETE: `Delete ${what}` }[c.kind];
}

/** Tells the user what happened when the same transaction was also changed on another device (E28-04). */
export function conflictText(c: QueuedChange, outcome: Outcome): string | null {
  const amount = c.transaction ? ` to ${formatLKR(c.transaction.amount)}` : '';
  switch (outcome) {
    case 'REPLACED_NEWER':
      return c.kind === 'DELETE'
        ? 'You deleted a transaction offline that was also changed on another device. It is deleted, because your change was the latest.'
        : `Your offline change${amount} replaced a change made on another device, because yours was the latest.`;
    case 'KEPT_SERVER':
      return `Your offline change${amount} was not used: the transaction was changed later on another device, and that version was kept.`;
    case 'GONE':
      return `Your offline change${amount} was not used: the transaction was deleted on another device.`;
    default:
      return null;
  }
}

export async function refreshPending(): Promise<void> {
  const user = useAuthStore.getState().user?.id;
  const pending = user ? await queue.list(user).catch(() => []) : [];
  useOfflineStore.setState({ pending });
}

async function settle(sent: QueuedChange, r: SyncResult): Promise<SyncNotice | null> {
  if (r.outcome === 'REJECTED') {
    // the user may have removed it meanwhile
    if (await queue.get(sent.clientId)) await queue.put({ ...sent, error: r.message ?? 'The server could not save this entry.' });
    return null;
  }
  await queue.remove(sent.clientId);
  const text = conflictText(sent, r.outcome);
  return text ? { id: uuid(), text } : null;
}

async function sendAll(): Promise<void> {
  const user = useAuthStore.getState().user?.id;
  if (!user) return;
  const waiting = (await queue.list(user)).filter((c) => !c.error);
  if (waiting.length === 0) return;
  useOfflineStore.setState({ syncing: true });
  try {
    for (let i = 0; i < waiting.length; i += BATCH) {
      const part = waiting.slice(i, i + BATCH);
      const results = await api<SyncResult[]>('/api/sync/transactions', {
        method: 'POST',
        body: {
          sentAt: new Date().toISOString(),
          changes: part.map(({ clientId, kind, transactionId, changedAt, baseAt, transaction }) => ({ clientId, kind, transactionId, changedAt, baseAt, transaction })),
        },
      });
      const notices = await Promise.all(part.map((c) => {
        const r = results.find((x) => x.clientId === c.clientId);
        return r ? settle(c, r) : null;
      }));
      useOfflineStore.setState((s) => ({ notices: [...s.notices, ...notices.filter((n): n is SyncNotice => n !== null)] }));
    }
  } finally {
    useOfflineStore.setState({ syncing: false });
    await refreshPending();
  }
  await invalidateFinance();
}

let running: Promise<void> | null = null;

/**
 * Sends the queue. Safe to call often: one run at a time per tab, one tab at a time where the browser supports locks,
 * and the server ignores ids it already knows. After an error the queue stays as it is for the next attempt.
 */
export function syncNow(): Promise<void> {
  running ??= Promise.resolve(navigator.locks ? navigator.locks.request('dayora-sync', sendAll) : sendAll())
    .then(() => undefined, () => undefined)
    .finally(() => {
      running = null;
    });
  return running;
}

export async function retry(c: QueuedChange): Promise<void> {
  await queue.put({ ...c, error: undefined });
  await refreshPending();
  await syncNow();
}

export async function discard(c: QueuedChange): Promise<void> {
  await queue.remove(c.clientId);
  await refreshPending();
}
