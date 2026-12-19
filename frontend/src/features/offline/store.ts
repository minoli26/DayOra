import { create } from 'zustand';
import type { QueuedChange } from './db';

export interface SyncNotice {
  id: string;
  text: string;
}

interface OfflineState {
  /** What the browser says. False means that requests certainly do not leave the device. */
  online: boolean;
  /** Whether the last request got an answer. Also false with a weak signal, when the browser still says "online". */
  reachable: boolean;
  syncing: boolean;
  pending: QueuedChange[];
  notices: SyncNotice[];
  dismiss: (id: string) => void;
}

/** What the "pending sync" indicator shows. IndexedDB holds the real queue. */
export const useOfflineStore = create<OfflineState>((set) => ({
  online: typeof navigator === 'undefined' || navigator.onLine,
  reachable: true,
  syncing: false,
  pending: [],
  notices: [],
  dismiss: (id) => set((s) => ({ notices: s.notices.filter((n) => n.id !== id) })),
}));
