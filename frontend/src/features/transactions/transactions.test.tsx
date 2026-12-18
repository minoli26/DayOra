import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { renderWithProviders, mockFetch } from '@/test/utils';
import { groupByDay, selectableCategories, validateTransaction } from './utils';
import { TransactionForm } from './components/TransactionForm';
import { WalletsPage } from './pages/WalletsPage';
import type { Category, Transaction } from './api';

const cat = (id: string, name: string, children: Category[] = []): Category =>
  ({ id, parentId: null, name, icon: 'circle', color: '#000000', hidden: false, system: true, children });

const tree: Category[] = [
  cat('food', 'Food', [{ ...cat('tea', 'Tea time & snacks'), parentId: 'food' }]),
  cat('print', 'Stationery & Printing'),
];

const tx = (id: string, at: string, amount: number): Transaction => ({
  id, type: 'EXPENSE', amount, walletId: 'w', walletName: 'Cash', toWalletId: null, toWalletName: null,
  categoryId: 'tea', categoryName: 'Tea', parentCategoryName: 'Food', categoryIcon: 'coffee', categoryColor: '#f97316',
  paymentMethod: 'CASH', incomeType: null, occurredAt: at, note: null, merchant: null, hasReceipt: false, receiptUrl: null,
});

describe('transactions feature', () => {
  it('groups by local day, newest first, using full-day totals', () => {
    const groups = groupByDay(
      [tx('1', new Date(2026, 10, 28, 9).toISOString(), 80), tx('2', new Date(2026, 10, 27, 20).toISOString(), 450)],
      [{ date: '2026-11-28', expense: 530, income: 0 }],
    );
    expect(groups.map((g) => g.date)).toEqual(['2026-11-28', '2026-11-27']);
    expect(groups[0].expense).toBe(530);
  });

  it('only leaf categories are selectable', () => {
    const options = selectableCategories(tree);
    expect(options[0].options.map((o) => o.id)).toEqual(['tea']);
    expect(options[1].options.map((o) => o.id)).toEqual(['print']);
  });

  it('validates like the API', () => {
    expect(validateTransaction({ type: 'EXPENSE', amount: 0 })).toEqual({ amount: expect.any(String), categoryId: expect.any(String) });
    expect(validateTransaction({ type: 'INCOME', amount: 10 })).toHaveProperty('incomeType');
    expect(validateTransaction({ type: 'TRANSFER', amount: 10, walletId: 'a', toWalletId: 'a' })).toHaveProperty('toWalletId');
    expect(validateTransaction({ type: 'EXPENSE', amount: 80, categoryId: 'tea' })).toEqual({});
  });

  it('records an expense from the form', async () => {
    const calls: { url: string; init?: RequestInit }[] = [];
    mockFetch((url, init) => {
      calls.push({ url, init });
      if (url.includes('/api/categories')) return [200, tree];
      if (url.includes('/api/wallets')) return [200, { totalBalance: 0, wallets: [{ id: 'w1', name: 'Cash', type: 'CASH', balance: 0, openingBalance: 0, archived: false }] }];
      return [201, tx('new', new Date().toISOString(), 80)];
    });
    const onClose = vi.fn();
    renderWithProviders(<TransactionForm open onClose={onClose} />);
    await screen.findByRole('option', { name: 'Tea time & snacks' });

    await userEvent.click(screen.getByRole('button', { name: 'Add' }));
    expect(screen.getByText('Enter an amount greater than 0')).toBeInTheDocument();

    await userEvent.type(screen.getByLabelText('Amount (Rs.)'), '80');
    await userEvent.selectOptions(screen.getByLabelText('Category'), 'tea');
    await userEvent.type(screen.getByLabelText('Note'), 'tea');
    await userEvent.click(screen.getByRole('button', { name: 'Add' }));

    await waitFor(() => expect(onClose).toHaveBeenCalled());
    const post = calls.find((c) => c.init?.method === 'POST')!;
    expect(JSON.parse(String(post.init!.body))).toMatchObject({ type: 'EXPENSE', amount: 80, categoryId: 'tea', walletId: 'w1', note: 'tea' });
  });
});

describe('wallets - delete', () => {
  it('explains why a used wallet cannot be deleted', async () => {
    const wallets = { totalBalance: 0, wallets: [{ id: 'w1', name: 'Old card', type: 'CREDIT_CARD', openingBalance: 0, balance: 0, archived: false }] };
    mockFetch((_url, init) => {
      if (init?.method === 'DELETE') {
        return [400, { code: 'WALLET_IN_USE', message: "This wallet has 3 transactions, so it can't be deleted. Archive it to hide it instead." }];
      }
      return [200, wallets];
    });
    renderWithProviders(<WalletsPage />);
    expect(await screen.findByText('Credit card')).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Delete' }));
    await userEvent.click(within(screen.getByRole('dialog')).getByRole('button', { name: 'Delete' }));
    expect(await screen.findByText(/has 3 transactions/)).toBeInTheDocument();
  });
});
