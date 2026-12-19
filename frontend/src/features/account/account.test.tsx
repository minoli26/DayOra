import 'fake-indexeddb/auto';
import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { queue, responses } from '@/features/offline/db';
import { useAuthStore } from '@/stores/authStore';
import { renderWithProviders } from '@/test/utils';
import { YourDataPage } from './YourDataPage';

const answer = (status: number, body?: unknown) => new Response(body === undefined ? null : JSON.stringify(body), { status });

describe('your data', () => {
  beforeEach(() => {
    useAuthStore.setState({ accessToken: 'a', refreshToken: null, user: { id: 'u1', name: 'Nimal' } as never });
  });
  afterEach(() => vi.restoreAllMocks());

  it('downloads the chosen format', async () => {
    const fetched = vi.spyOn(globalThis, 'fetch').mockImplementation(async () => answer(200, {}));
    URL.createObjectURL = vi.fn(() => 'blob:x');
    URL.revokeObjectURL = vi.fn();
    renderWithProviders(<YourDataPage />);
    await userEvent.click(screen.getByRole('button', { name: /CSV files/ }));
    await waitFor(() => expect(String(fetched.mock.calls[0]?.[0])).toBe('/api/account/export?format=CSV'));
    await waitFor(() => expect(URL.createObjectURL).toHaveBeenCalled());
  });

  it('deletes the account after the password and leaves nothing on the device', async () => {
    const change = { kind: 'DELETE', transactionId: 't', changedAt: '2026-01-01', baseAt: null, transaction: null } as const;
    await queue.put({ ...change, clientId: 'mine', userId: 'u1' });
    await queue.put({ ...change, clientId: 'other', userId: 'u2' });
    await responses.put('u1', '/api/wallets', { total: 1 });
    const bodies: string[] = [];
    vi.spyOn(globalThis, 'fetch').mockImplementation(async (_url, init) => {
      bodies.push(String(init?.body));
      return bodies.length === 1 ? answer(400, { code: 'WRONG_PASSWORD', message: 'That password is not correct.', status: 400 }) : answer(204);
    });
    renderWithProviders(<YourDataPage />);
    await userEvent.click(screen.getByRole('button', { name: 'Delete account' }));
    const confirm = screen.getByRole('button', { name: 'Delete everything' });
    expect(confirm).toBeDisabled();

    await userEvent.type(screen.getByLabelText('Your password'), 'wrong');
    await userEvent.click(confirm);
    expect(await screen.findByText('That password is not correct.')).toBeInTheDocument();
    expect(useAuthStore.getState().accessToken).toBe('a');

    await userEvent.click(confirm);
    await waitFor(() => expect(useAuthStore.getState().accessToken).toBeNull());
    expect(JSON.parse(bodies[0])).toEqual({ password: 'wrong' });
    expect(await queue.list('u1')).toHaveLength(0);
    expect(await queue.list('u2')).toHaveLength(1);
    expect(await responses.get('u1', '/api/wallets')).toBeUndefined();
  });
});
