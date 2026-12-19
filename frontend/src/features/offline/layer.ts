import { buildUrl, type OfflineLayer, type RequestOptions } from '@/lib/api';
import { useAuthStore } from '@/stores/authStore';
import type { Category, Favourite, Transaction, TransactionRequest, WalletSummary } from '@/features/transactions/api';
import { queue, responses, type QueuedChange } from './db';
import { useOfflineStore } from './store';
import { refreshPending } from './sync';
import { uuid } from './uuid';

const CREATE = '/api/transactions';
const ONE = /^\/api\/transactions\/([0-9a-f-]{36})$/;
const FAVOURITE = /^\/api\/favourites\/([0-9a-f-]{36})\/use$/;
/** Answers kept on the device. Enough to add expenses and look at recent ones. */
const KEEP = /^\/api\/(categories|wallets|favourites|favourites\/suggestions|transactions|transactions\/summary|today|safe-to-spend|bills\/upcoming)$/;

const userId = () => useAuthStore.getState().user?.id;
const isGet = (opts: RequestOptions) => (opts.method ?? 'GET') === 'GET';
const txKey = (id: string) => `/tx/${id}`;

/** Transactions of a list are also stored one by one: their load time is the base version of an offline edit. */
async function remember(user: string, url: string, path: string, data: unknown) {
  await responses.put(user, url, data);
  const items = path === CREATE ? (data as { items?: Transaction[] }).items ?? [] : [];
  await Promise.all(items.map((t) => responses.put(user, txKey(t.id), null)));
}

/** What the screens get back for an entry that is still waiting. */
async function localCopy(user: string, id: string, req: TransactionRequest): Promise<Transaction> {
  const [tree, wallets] = await Promise.all([
    responses.get(user, buildUrl('/api/categories', { includeHidden: false })), responses.get(user, buildUrl('/api/wallets'))]);
  const parents = (tree?.data as Category[] | undefined) ?? [];
  const parent = parents.find((p) => p.id === req.categoryId || p.children.some((c) => c.id === req.categoryId));
  const category = parent?.id === req.categoryId ? parent : parent?.children.find((c) => c.id === req.categoryId);
  const wallet = (wallets?.data as WalletSummary | undefined)?.wallets.find((w) => w.id === req.walletId);
  return {
    id, type: req.type, amount: req.amount, walletId: req.walletId ?? '', walletName: wallet?.name ?? null,
    toWalletId: req.toWalletId ?? null, toWalletName: null, categoryId: req.categoryId ?? null,
    categoryName: category?.name ?? null, parentCategoryName: parent && parent !== category ? parent.name : null,
    categoryIcon: category?.icon ?? null, categoryColor: category?.color ?? null, paymentMethod: req.paymentMethod ?? 'CASH',
    incomeType: req.incomeType ?? null, occurredAt: req.occurredAt ?? new Date().toISOString(), note: req.note ?? null,
    merchant: req.merchant ?? null, hasReceipt: false, receiptUrl: null,
  };
}

async function enqueue(user: string, change: Omit<QueuedChange, 'userId' | 'changedAt' | 'error'>) {
  await queue.put({ ...change, userId: user, changedAt: new Date().toISOString() });
  await refreshPending();
}

/** A new expense gets its time when it is entered, not when it is sent. */
const stamped = (req: TransactionRequest): TransactionRequest => ({ ...req, occurredAt: req.occurredAt ?? new Date().toISOString() });

async function enqueueNew(user: string, clientId: string, req: TransactionRequest) {
  await enqueue(user, { clientId, kind: 'CREATE', transactionId: null, baseAt: null, transaction: req });
  return { value: await localCopy(user, clientId, req) };
}

async function enqueueChange(user: string, transactionId: string, kind: 'UPDATE' | 'DELETE', transaction: TransactionRequest | null) {
  // several offline edits of one transaction are one change: only the last state counts
  const earlier = (await queue.list(user)).find((c) => c.transactionId === transactionId);
  const baseAt = earlier ? earlier.baseAt : (await responses.get(user, txKey(transactionId)))?.at ?? null;
  await enqueue(user, { clientId: uuid(), kind, transactionId, baseAt, transaction });
  if (earlier) {
    await queue.remove(earlier.clientId);
    await refreshPending();
  }
}

export const offlineLayer: OfflineLayer = {
  prepare(path, opts) {
    if (opts.method !== 'POST' || path !== CREATE) return opts;
    // the id makes a retry safe when the server saved the expense but the answer got lost
    return { ...opts, body: stamped(opts.body as TransactionRequest), query: { ...opts.query, clientId: uuid() } };
  },

  loaded(path, opts, data) {
    if (!useOfflineStore.getState().reachable) useOfflineStore.setState({ reachable: true });
    const user = userId();
    if (!user || !isGet(opts) || !KEEP.test(path)) return;
    // storage can be full or blocked (private window): then there is simply nothing to show offline
    void remember(user, buildUrl(path, opts.query), path, data).catch(() => undefined);
  },

  async recover(path, opts) {
    useOfflineStore.setState({ reachable: false });
    const user = userId();
    if (!user) return undefined;
    if (isGet(opts)) {
      if (!KEEP.test(path)) return undefined;
      const stored = await responses.get(user, buildUrl(path, opts.query)).catch(() => undefined);
      return stored ? { value: stored.data } : undefined;
    }
    if (opts.method === 'POST' && path === CREATE) {
      return enqueueNew(user, String(opts.query?.clientId), opts.body as TransactionRequest);
    }
    const id = ONE.exec(path)?.[1];
    if (id && opts.method === 'PUT') {
      const req = opts.body as TransactionRequest;
      await enqueueChange(user, id, 'UPDATE', req);
      return { value: await localCopy(user, id, req) };
    }
    if (id && opts.method === 'DELETE') {
      await enqueueChange(user, id, 'DELETE', null);
      return { value: undefined };
    }
    // The next two have no client id. Queue them only when the device is offline, so the request certainly never left.
    if (opts.method !== 'POST' || useOfflineStore.getState().online) return undefined;
    if (path === '/api/smart-entry/confirm') {
      return enqueueNew(user, uuid(), stamped((opts.body as { transaction: TransactionRequest }).transaction));
    }
    const favourite = FAVOURITE.exec(path)?.[1];
    const list = favourite ? ((await responses.get(user, buildUrl('/api/favourites')))?.data as Favourite[] | undefined) : undefined;
    const f = list?.find((x) => x.id === favourite);
    if (!f) return undefined;
    return enqueueNew(user, uuid(), stamped({
      type: 'EXPENSE', amount: f.amount, categoryId: f.categoryId, walletId: f.walletId, paymentMethod: f.paymentMethod, note: f.note ?? f.label,
    }));
  },
};
