import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { mockFetch, renderWithProviders } from '@/test/utils';
import type { Insight } from '@/features/insights/api';
import { InsightsPage } from '@/features/insights/pages/InsightsPage';

const base: Insight = {
  id: 'i1', ruleCode: 'SPENDING_TREND', type: 'SPENDING', severity: 'WARNING', title: 'Food spending is rising every week',
  message: 'It went up.', reason: 'Each week was higher.',
  snapshot: { suggestedBudget: 2150, weeks: [{ from: '2026-11-30', amount: 1900 }, { from: '2026-12-07', amount: 2500 }, { from: '2026-12-14', amount: 3200 }] },
  actionKind: 'SET_BUDGET', actionLabel: 'Set this budget', actionLink: '/budgets', actionRuns: true, status: 'NEW', useful: null,
  resolved: false, rank: 2, createdAt: '2026-12-21T02:00:00Z',
};
const tx = {
  id: 't1', type: 'EXPENSE', amount: 3400, walletId: 'w1', categoryId: 'c1', paymentMethod: 'CASH', occurredAt: '2026-12-20T07:00:00Z',
  note: 'Canteen lunch', merchant: null,
};

function server(insight: Insight) {
  const calls: { method: string; url: string; body: unknown }[] = [];
  mockFetch((url, init) => {
    const method = init?.method ?? 'GET';
    if (method !== 'GET' && !url.includes('/seen')) calls.push({ method, url, body: init?.body ? JSON.parse(String(init.body)) : null });
    if (url.includes('/seen')) return [204, undefined];
    if (url.includes('/api/categories')) {
      return [200, [{ id: 'p', parentId: null, name: 'Food', children: [
        { id: 'c1', parentId: 'p', name: 'Lunch', children: [] }, { id: 'c2', parentId: 'p', name: 'Dinner', children: [] }] }]];
    }
    if (url.includes('/api/transactions')) return [200, tx];
    if (url.includes('/act')) return [200, insight];
    return [200, [insight]];
  });
  return calls;
}

describe('analytics insights', () => {
  it('shows the weeks and the suggested budget of a trend', async () => {
    server(base);
    renderWithProviders(<InsightsPage />);
    const card = within(await screen.findByRole('article', { name: base.title }));
    expect(card.getByText(/suggested budget of Rs\. 2,150/)).toBeInTheDocument();
    expect(card.getByText(/Week from 14 Dec: Rs\. 3,200/)).toBeInTheDocument();
    expect(card.getByRole('button', { name: 'Set this budget' })).toBeInTheDocument();
  });

  it('corrects the amount and category, then closes the insight', async () => {
    const calls = server({ ...base, ruleCode: 'UNUSUAL_EXPENSE', title: 'Is Rs. 3,400 for Canteen lunch right?', snapshot: { transactionId: 't1' },
      actionKind: 'CONFIRM_EXPENSE', actionLabel: 'Yes, it is right', actionLink: null });
    renderWithProviders(<InsightsPage />);
    expect(await screen.findByRole('button', { name: 'Yes, it is right' })).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'No, correct it' }));
    const amount = await screen.findByLabelText(/Amount/);
    await userEvent.clear(amount);
    await userEvent.type(amount, '340');
    await screen.findByRole('option', { name: 'Dinner' });
    await userEvent.selectOptions(screen.getByLabelText('Category'), 'c2');
    await userEvent.click(screen.getByRole('button', { name: 'Save correction' }));
    await waitFor(() => expect(calls.map((c) => c.method)).toEqual(['PUT', 'POST']));
    expect(calls[0].body).toMatchObject({ amount: 340, categoryId: 'c2', note: 'Canteen lunch', walletId: 'w1' });
    expect(calls[1].url).toContain('/i1/act');
  });
});
