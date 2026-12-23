import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { mockFetch, renderWithProviders } from '@/test/utils';
import type { Insight } from './api';
import { snapshotRows, typeLabel } from './utils';
import { InsightsPage } from './pages/InsightsPage';

const insight = (over: Partial<Insight> = {}): Insight => ({
  id: 'i1', ruleCode: 'PAYMENT_RESERVE', type: 'PAYMENT', severity: 'WARNING', title: 'Keep Rs. 12,000 ready for Boarding fee',
  message: 'It is due on Sat 26 Dec and you are Rs. 2,000 short.', reason: 'Your balance is Rs. 15,000.',
  snapshot: { billId: 'b1', amount: 12000, daysUntilDue: 5, dueDate: '2026-12-26', reservedForThis: false },
  actionKind: 'RESERVE_BILL', actionLabel: 'Reserve now', actionLink: '/bills', actionRuns: true, status: 'NEW', useful: null,
  resolved: false, rank: 2, createdAt: '2026-12-21T06:00:00Z', ...over,
});

function server(list: Insight[]) {
  const calls: { url: string; method: string; body: unknown }[] = [];
  mockFetch((url, init) => {
    const method = init?.method ?? 'GET';
    if (method !== 'GET') calls.push({ url, method, body: init?.body ? JSON.parse(String(init.body)) : null });
    if (url.includes('/seen')) return [204, undefined];
    if (method !== 'GET') return [200, list[0] ?? {}];
    if (url.includes('/priorities')) {
      return [200, [{ rank: 1, score: 88, overdue: false, reason: 'Due tomorrow · Costs Rs. 9,000, 90% of your balance',
        item: { id: 'BILL:b', type: 'BILL', title: 'Boarding fee', subtitle: null, color: null, dueAt: null, timed: false, importance: 0.7, importanceLabel: 'Payment', cost: 9000, link: '/bills' } }]];
    }
    if (url.includes('/bill-reservations')) return [200, [{ billId: 'b', name: 'Electricity', dueDate: '2026-12-28', billAmount: 2000, reserved: 1500 }]];
    if (url.includes('/insight-rules')) return [200, [{ code: 'BUDGET_PACE', type: 'BUDGET', name: 'Budget running low', description: 'd.', enabled: true, usefulness: 1.6 }]];
    return [200, list];
  });
  return calls;
}

describe('insights', () => {
  it('formats the stored data and hides ids', () => {
    expect(snapshotRows(insight().snapshot)).toEqual([
      { label: 'Amount', value: 'Rs. 12,000' }, { label: 'Days until due', value: '5' }, { label: 'Due on', value: '26 Dec 2026' },
    ]);
    expect(typeLabel('CASHFLOW')).toBe('Cash flow');
    expect(typeLabel('OTHER')).toBe('Other');
  });

  it('explains an insight, runs its action and stores feedback', async () => {
    const calls = server([insight()]);
    renderWithProviders(<InsightsPage />);
    const card = within(await screen.findByRole('article', { name: /Keep Rs\. 12,000 ready/ }));
    await userEvent.click(card.getByRole('button', { name: /Why am I seeing this/ }));
    expect(card.getByText('Your balance is Rs. 15,000.')).toBeInTheDocument();

    await userEvent.click(card.getByRole('button', { name: 'Useful' }));
    await waitFor(() => expect(calls).toContainEqual(expect.objectContaining({ url: expect.stringContaining('/i1/feedback'), body: { useful: true } })));
    await userEvent.click(card.getByRole('button', { name: 'Reserve now' }));
    await waitFor(() => expect(calls.some((c) => c.url.includes('/i1/act'))).toBe(true));
    await userEvent.click(card.getByRole('button', { name: /^Dismiss/ }));
    await waitFor(() => expect(calls).toContainEqual(expect.objectContaining({ url: expect.stringContaining('/i1/dismiss'), body: { dismissed: true } })));
  });

  it('opens the insight that was clicked on the Today page', async () => {
    server([insight(), insight({ id: 'i2', title: 'Other', reason: 'Another reason.' })]);
    renderWithProviders(<InsightsPage />, { route: '/insights?open=i1' });
    expect(await screen.findByText('Your balance is Rs. 15,000.')).toBeInTheDocument();
    expect(screen.queryByText('Another reason.')).not.toBeInTheDocument();
  });

  it('filters by type and severity', async () => {
    server([]);
    renderWithProviders(<InsightsPage />);
    await userEvent.click(await screen.findByRole('button', { name: /Filter/ }));
    await userEvent.selectOptions(screen.getByLabelText('Type'), 'BUDGET');
    await userEvent.selectOptions(screen.getByLabelText('Severity'), 'CRITICAL');
    expect(await screen.findByText('Nothing matches these filters.')).toBeInTheDocument();
    const urls = vi.mocked(fetch).mock.calls.map(([u]) => String(u));
    expect(urls.some((u) => u.includes('type=BUDGET') && u.includes('severity=CRITICAL'))).toBe(true);
  });

  it('ranks what to do first and lists reserved money', async () => {
    server([]);
    renderWithProviders(<InsightsPage />, { route: '/insights?tab=first' });
    expect(await screen.findByText(/90% of your balance/)).toBeInTheDocument();
    expect(await screen.findByRole('button', { name: 'Release the money for Electricity' })).toBeInTheDocument();
  });

  it('switches a rule off', async () => {
    const calls = server([]);
    renderWithProviders(<InsightsPage />, { route: '/insights?tab=rules' });
    expect(await screen.findByText(/Shown higher, because you found it useful/)).toBeInTheDocument();
    await userEvent.click(screen.getByRole('switch', { name: /Budget running low/ }));
    await waitFor(() => expect(calls[0]).toMatchObject({ method: 'PUT', body: { enabled: false } }));
  });
});
