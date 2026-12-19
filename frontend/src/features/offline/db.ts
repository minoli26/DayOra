import type { TransactionRequest } from '@/features/transactions/api';

export type ChangeKind = 'CREATE' | 'UPDATE' | 'DELETE';

/** A change made without a connection, waiting in IndexedDB (E28-03). */
export interface QueuedChange {
  clientId: string;
  userId: string;
  kind: ChangeKind;
  transactionId: string | null;
  changedAt: string;
  /** When this device last loaded the transaction; lets the server notice changes made elsewhere. */
  baseAt: string | null;
  transaction: TransactionRequest | null;
  /** Why the server refused it. Stays until the user tries again or removes it. */
  error?: string;
}

interface StoredResponse {
  key: string;
  userId: string;
  at: string;
  data: unknown;
}

let opening: Promise<IDBDatabase> | null = null;

function open(): Promise<IDBDatabase> {
  opening ??= new Promise<IDBDatabase>((resolve, reject) => {
    const req = indexedDB.open('dayora-offline', 1);
    req.onupgradeneeded = () => {
      req.result.createObjectStore('queue', { keyPath: 'clientId' });
      req.result.createObjectStore('responses', { keyPath: 'key' });
    };
    req.onsuccess = () => resolve(req.result);
    req.onerror = () => reject(req.error);
  }).catch((err) => {
    opening = null;
    throw err;
  });
  return opening;
}

async function run<T>(store: 'queue' | 'responses', mode: IDBTransactionMode, work: (s: IDBObjectStore) => IDBRequest<T>): Promise<T> {
  const tx = (await open()).transaction(store, mode);
  const req = work(tx.objectStore(store));
  return new Promise<T>((resolve, reject) => {
    // wait for the whole transaction: only then is the data safe on disk
    tx.oncomplete = () => resolve(req.result);
    tx.onerror = () => reject(tx.error);
    tx.onabort = () => reject(tx.error);
  });
}

export const queue = {
  /** The user's changes, oldest first. Entries of other accounts on this device stay untouched. */
  list: async (userId: string) =>
    (await run<QueuedChange[]>('queue', 'readonly', (s) => s.getAll()))
      .filter((c) => c.userId === userId)
      .sort((a, b) => a.changedAt.localeCompare(b.changedAt)),
  get: (clientId: string) => run<QueuedChange | undefined>('queue', 'readonly', (s) => s.get(clientId)),
  put: (c: QueuedChange) => run('queue', 'readwrite', (s) => s.put(c)),
  remove: (clientId: string) => run('queue', 'readwrite', (s) => s.delete(clientId)),
  /** Only after the account was deleted: unsent entries are otherwise kept. */
  clear: async (userId: string) => {
    for (const c of await queue.list(userId)) await queue.remove(c.clientId);
  },
};

const responseKey = (userId: string, url: string) => `${userId} ${url}`;

/** Last answers of a few GET requests, so the expense form and lists work without a connection. */
export const responses = {
  get: (userId: string, url: string) => run<StoredResponse | undefined>('responses', 'readonly', (s) => s.get(responseKey(userId, url))),
  put: (userId: string, url: string, data: unknown) =>
    run('responses', 'readwrite', (s) => s.put({ key: responseKey(userId, url), userId, at: new Date().toISOString(), data })),
  clear: () => run('responses', 'readwrite', (s) => s.clear()),
};
