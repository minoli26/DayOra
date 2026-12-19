import 'fake-indexeddb/auto';
import { act, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { setOfflineLayer } from '@/lib/api';
import { useAuthStore } from '@/stores/authStore';
import { mockFetch, renderWithProviders } from '@/test/utils';
import { refreshSession } from '@/features/auth/session';
import { txApi, type TransactionRequest } from '@/features/transactions/api';
import { SyncStatus } from './components/SyncStatus';
import { queue, responses } from './db';
import { offlineLayer } from './layer';
import { OfflinePage } from './pages/OfflinePage';
import { useOfflineStore } from './store';
import { conflictText, refreshPending, syncNow } from './sync';

const ID = '11111111-1111-4111-8111-111111111111';
const lunch: TransactionRequest = { type: 'EXPENSE', amount: 450, categoryId: 'c1', walletId: 'w1', note: 'Lunch' };

const noSignal = () => vi.spyOn(globalThis, 'fetch').mockImplementation(async () => { throw new TypeError('Failed to fetch'); });

/** Accepts everything with the given outcome and records the changes it got. */
function server(outcome = 'APPLIED', message: string | null = null) {
  const sent: { clientId: string; kind: string; transaction: TransactionRequest | null; transactionId: string | null }[] = [];
  mockFetch((url, init) => {
    if (!url.includes('/api/sync/')) return [200, []];
    const { changes } = JSON.parse(String(init?.body)) as { changes: typeof sent };
    sent.push(...changes);
    return [200, changes.map((c) => ({ clientId: c.clientId, outcome, transactionId: c.transactionId, message }))];
  });
  return sent;
}

describe('offline', () => {
  beforeEach(async () => {
    setOfflineLayer(offlineLayer);
    useAuthStore.setState({ accessToken: 'a', refreshToken: 'r', user: { id: 'u1', name: 'N', email: 'e', role: 'USER' } });
    for (const c of [...(await queue.list('u1')), ...(await queue.list('u2'))]) await queue.remove(c.clientId);
    await responses.clear();
    useOfflineStore.setState({ online: true, reachable: true, pending: [], notices: [], syncing: false });
  });
  afterEach(() => {
    setOfflineLayer(null);
    useAuthStore.getState().clear();
  });

  it('keeps an expense without a connection and sends it once', async () => {
    noSignal();
    const tx = await txApi.create(lunch);
    expect(tx).toMatchObject({ amount: 450, note: 'Lunch' });
    renderWithProviders(<SyncStatus />);
    expect(await screen.findByText('1 pending sync')).toBeInTheDocument();

    // no signal yet: nothing is lost
    await act(() => syncNow());
    expect(await queue.list('u1')).toHaveLength(1);

    const sent = server();
    await act(async () => { await Promise.all([syncNow(), syncNow()]); });
    expect(sent).toHaveLength(1);
    expect(sent[0]).toMatchObject({ kind: 'CREATE', clientId: tx.id, transaction: { amount: 450, occurredAt: expect.any(String) } });
    expect(await queue.list('u1')).toHaveLength(0);
    await waitFor(() => expect(screen.queryByText('1 pending sync')).not.toBeInTheDocument());
  });

  it('queues with the id of the first attempt, because the server may have saved it', async () => {
    const spy = noSignal();
    await txApi.create(lunch);
    const tried = new URL(String(spy.mock.calls[0][0]), 'http://x').searchParams.get('clientId');
    expect((await queue.list('u1'))[0].clientId).toBe(tried);
  });

  it('merges several offline edits of one transaction', async () => {
    noSignal();
    await txApi.update(ID, { ...lunch, amount: 500 });
    await txApi.update(ID, { ...lunch, amount: 600 });
    expect(await queue.list('u1')).toMatchObject([{ kind: 'UPDATE', transactionId: ID, transaction: { amount: 600 } }]);
    await txApi.remove(ID);
    expect(await queue.list('u1')).toMatchObject([{ kind: 'DELETE', transactionId: ID }]);
  });

  it('shows stored lists offline, but only to the same user', async () => {
    mockFetch(() => [200, { totalBalance: 1, wallets: [] }]);
    await txApi.wallets();
    await waitFor(async () => expect(await responses.get('u1', '/api/wallets')).toBeDefined());
    noSignal();
    await expect(txApi.wallets()).resolves.toMatchObject({ totalBalance: 1 });
    useAuthStore.setState({ user: { id: 'u2', name: 'M', email: 'f', role: 'USER' } });
    await expect(txApi.wallets()).rejects.toMatchObject({ code: 'OFFLINE' });
  });

  it('never sends the entries of another account', async () => {
    noSignal();
    await txApi.create(lunch);
    useAuthStore.setState({ user: { id: 'u2', name: 'M', email: 'f', role: 'USER' } });
    const sent = server();
    await syncNow();
    expect(sent).toHaveLength(0);
    expect(await queue.list('u1')).toHaveLength(1);
  });

  it('keeps a refused entry and lets the user try again or remove it', async () => {
    noSignal();
    await txApi.create(lunch);
    server('REJECTED', 'Choose a category');
    await syncNow();
    await refreshPending();
    renderWithProviders(<OfflinePage />);
    expect(await screen.findByText('Not saved: Choose a category')).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: /^Remove/ }));
    expect(await screen.findByText('Everything is saved on the server.')).toBeInTheDocument();
  });

  it('tells the user about a conflict', async () => {
    noSignal();
    await txApi.update(ID, { ...lunch, amount: 500 });
    server('KEPT_SERVER');
    await syncNow();
    renderWithProviders(<OfflinePage />);
    expect(await screen.findByRole('alert')).toHaveTextContent(/Rs\. 500 was not used: .* changed later on another device/);
    await userEvent.click(screen.getByRole('button', { name: 'Dismiss' }));
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
    expect(conflictText({ clientId: 'x', userId: 'u', kind: 'DELETE', transactionId: ID, changedAt: '', baseAt: null, transaction: null }, 'APPLIED')).toBeNull();
  });

  it('stays logged in when the session can not be refreshed without a connection', async () => {
    noSignal();
    await expect(refreshSession()).rejects.toMatchObject({ code: 'OFFLINE' });
    expect(useAuthStore.getState().refreshToken).toBe('r');
    mockFetch(() => [401, { code: 'INVALID_TOKEN', message: 'x', status: 401 }]);
    await expect(refreshSession()).resolves.toBe(false);
    expect(useAuthStore.getState().refreshToken).toBeNull();
  });
});
