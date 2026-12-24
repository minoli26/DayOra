import { useMemo, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { keepPreviousData, useMutation, useQuery } from '@tanstack/react-query';
import { ChevronLeft, ChevronRight, Filter, MoreVertical, Paperclip, Pencil, Plus, Receipt, Star, Trash2 } from 'lucide-react';
import { Badge, Button, Card, CategoryIcon, ConfirmDialog, EmptyState, ErrorBanner, Input, PageHeader, Select, Spinner } from '@/components/ui';
import { dayLabel, formatLKR, formatTime } from '@/lib/format';
import { invalidateFinance, queryClient } from '@/lib/queryClient';
import { cn } from '@/lib/cn';
import { txApi, type Transaction, type TransactionFilter, type TxType } from '../api';
import { SmartEntryButton } from '@/features/smart-entry/components/SmartEntryButton';
import { useCategories, useWallets } from '../hooks';
import { groupByDay, INCOME_LABELS } from '../utils';
import { CategorySelect } from '../components/CategorySelect';
import { TransactionForm } from '../components/TransactionForm';
import { ReceiptModal } from '../components/ReceiptModal';
import { QuickAdd } from '../components/QuickAdd';

const FILTER_KEYS: (keyof TransactionFilter)[] = ['from', 'to', 'categoryId', 'type', 'walletId', 'minAmount', 'maxAmount', 'q'];

/** E02-06 transaction history: filters, text search, paging, grouped by day with daily totals. */
export function TransactionsPage() {
  const [params, setParams] = useSearchParams();
  const filter = useMemo(() => Object.fromEntries(FILTER_KEYS.map((k) => [k, params.get(k) ?? ''])) as TransactionFilter, [params]);
  const page = Number(params.get('page') ?? 0);
  const [showFilters, setShowFilters] = useState(FILTER_KEYS.some((k) => params.get(k)));
  const [form, setForm] = useState<{ open: boolean; tx?: Transaction | null; type?: TxType }>({ open: false });
  const [deleting, setDeleting] = useState<Transaction | null>(null);
  const [receiptFor, setReceiptFor] = useState<Transaction | null>(null);
  const { data: tree = [] } = useCategories();
  const { data: wallets } = useWallets();

  const { data, isLoading, error, isFetching } = useQuery({
    queryKey: ['transactions', filter, page],
    queryFn: () => txApi.search(filter, page),
    placeholderData: keepPreviousData,
  });

  const remove = useMutation({
    mutationFn: (id: string) => txApi.remove(id),
    onSuccess: async () => {
      setDeleting(null);
      await invalidateFinance();
    },
  });
  const favourite = useMutation({
    mutationFn: (id: string) => txApi.favouriteFromTransaction(id),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['favourites'] }),
  });

  const update = (patch: Record<string, string>) => {
    const next = new URLSearchParams(params);
    Object.entries(patch).forEach(([k, v]) => (v ? next.set(k, v) : next.delete(k)));
    if (!('page' in patch)) next.delete('page');
    setParams(next, { replace: true });
  };

  const groups = groupByDay(data?.items ?? [], data?.dailyTotals);

  return (
    <div>
      <PageHeader
        title="Transactions"
        description="Every rupee in and out, grouped by day."
        actions={<>
          <Button variant="secondary" icon={<Filter className="h-4 w-4" />} onClick={() => setShowFilters(!showFilters)}>Filters</Button>
          <Button icon={<Plus className="h-4 w-4" />} onClick={() => setForm({ open: true, type: 'INCOME' })}>Add income</Button>
          <Button icon={<Plus className="h-4 w-4" />} onClick={() => setForm({ open: true, type: 'EXPENSE' })}>Add expense</Button>
          <SmartEntryButton />
        </>}
      />

      <Card className="mb-4">
        <QuickAdd editable />
      </Card>

      {showFilters && (
        <Card className="mb-4 grid grid-cols-2 gap-3 md:grid-cols-4">
          <div className="col-span-2"><Input label="Search note or merchant" value={filter.q ?? ''} onChange={(e) => update({ q: e.target.value })} placeholder="e.g. pickme" /></div>
          <Input label="From" type="date" value={filter.from ?? ''} onChange={(e) => update({ from: e.target.value })} />
          <Input label="To" type="date" value={filter.to ?? ''} onChange={(e) => update({ to: e.target.value })} />
          <div className="col-span-2"><CategorySelect allowAll tree={tree} value={filter.categoryId ?? ''} onChange={(id) => update({ categoryId: id })} /></div>
          <Select label="Type" value={filter.type ?? ''} onChange={(e) => update({ type: e.target.value })}>
            <option value="">All types</option>
            <option value="EXPENSE">Expenses</option>
            <option value="INCOME">Income</option>
            <option value="TRANSFER">Transfers</option>
          </Select>
          <Select label="Wallet" value={filter.walletId ?? ''} onChange={(e) => update({ walletId: e.target.value })}>
            <option value="">All wallets</option>
            {wallets?.wallets.map((w) => <option key={w.id} value={w.id}>{w.name}</option>)}
          </Select>
          <Input label="Min amount" type="number" value={filter.minAmount ?? ''} onChange={(e) => update({ minAmount: e.target.value })} />
          <Input label="Max amount" type="number" value={filter.maxAmount ?? ''} onChange={(e) => update({ maxAmount: e.target.value })} />
          <div className="col-span-2 flex items-end md:col-span-2">
            <Button variant="ghost" onClick={() => setParams({}, { replace: true })}>Clear filters</Button>
          </div>
        </Card>
      )}

      <ErrorBanner error={error} />
      {isLoading ? <Spinner /> : groups.length === 0 ? (
        <EmptyState icon={<Receipt className="h-8 w-8" />} title="No transactions yet"
                    description="Record your first expense - even a Rs. 80 tea counts."
                    action={<Button onClick={() => setForm({ open: true, type: 'EXPENSE' })}>Add expense</Button>} />
      ) : (
        <div className={cn('flex flex-col gap-4', isFetching && 'opacity-70')}>
          {groups.map((g) => (
            <section key={g.date} aria-label={dayLabel(g.date)}>
              <div className="mb-2 flex items-center justify-between px-1 text-sm">
                <h2 className="font-semibold">{dayLabel(g.date)}</h2>
                <div className="flex gap-3 text-muted">
                  {g.income > 0 && <span className="text-success">+{formatLKR(g.income)}</span>}
                  <span>Spent {formatLKR(g.expense)}</span>
                </div>
              </div>
              <Card className="divide-y divide-border p-0 sm:p-0">
                {g.items.map((t) => (
                  <TransactionRow key={t.id} tx={t}
                                  onEdit={() => setForm({ open: true, tx: t })}
                                  onDelete={() => setDeleting(t)}
                                  onReceipt={() => setReceiptFor(t)}
                                  onFavourite={() => favourite.mutate(t.id)} />
                ))}
              </Card>
            </section>
          ))}
          {data && data.totalPages > 1 && (
            <div className="flex items-center justify-center gap-3">
              <Button variant="secondary" size="sm" disabled={page === 0} onClick={() => update({ page: String(page - 1) })}
                      icon={<ChevronLeft className="h-4 w-4" />}>Newer</Button>
              <span className="text-sm text-muted">Page {page + 1} of {data.totalPages}</span>
              <Button variant="secondary" size="sm" disabled={page + 1 >= data.totalPages} onClick={() => update({ page: String(page + 1) })}>
                Older <ChevronRight className="h-4 w-4" />
              </Button>
            </div>
          )}
        </div>
      )}

      <TransactionForm open={form.open} transaction={form.tx} defaultType={form.type} onClose={() => setForm({ open: false })} />
      <ConfirmDialog open={Boolean(deleting)} title="Delete transaction?"
                     message={`This removes ${deleting ? formatLKR(deleting.amount) : ''} and updates your balance and budgets. If it paid a bill, that bill becomes unpaid again.`}
                     loading={remove.isPending} onCancel={() => setDeleting(null)} onConfirm={() => deleting && remove.mutate(deleting.id)} />
      <ReceiptModal transaction={receiptFor} onClose={() => setReceiptFor(null)} />
    </div>
  );
}

function TransactionRow({ tx, onEdit, onDelete, onReceipt, onFavourite }: {
  tx: Transaction;
  onEdit: () => void;
  onDelete: () => void;
  onReceipt: () => void;
  onFavourite: () => void;
}) {
  const [menu, setMenu] = useState(false);
  const act = (fn: () => void) => () => {
    setMenu(false);
    fn();
  };
  const title = tx.type === 'TRANSFER' ? `${tx.walletName} -> ${tx.toWalletName}`
    : tx.type === 'INCOME' ? INCOME_LABELS[tx.incomeType ?? 'OTHER'] : tx.note || tx.categoryName;
  const subtitle = tx.type === 'EXPENSE'
    ? [tx.parentCategoryName ? `${tx.parentCategoryName} / ${tx.categoryName}` : tx.categoryName, tx.merchant].filter(Boolean).join(' - ')
    : tx.note ?? tx.walletName;
  const amountClass = tx.type === 'INCOME' ? 'text-success' : tx.type === 'TRANSFER' ? 'text-muted' : 'text-fg';

  return (
    <div className="flex items-center gap-3 px-4 py-3">
      {tx.type === 'EXPENSE' ? <CategoryIcon name={tx.categoryIcon} color={tx.categoryColor} />
        : <CategoryIcon name={tx.type === 'INCOME' ? 'wallet' : 'circle'} color={tx.type === 'INCOME' ? '#16a34a' : '#64748b'} />}
      <button type="button" onClick={onEdit} className="min-w-0 flex-1 text-left">
        <p className="truncate text-sm font-medium">{title}</p>
        <p className="truncate text-xs text-muted">{formatTime(tx.occurredAt)} - {subtitle}</p>
      </button>
      {tx.hasReceipt && <Badge tone="neutral"><Paperclip className="h-3 w-3" />Receipt</Badge>}
      <span className={cn('whitespace-nowrap text-sm font-semibold', amountClass)}>
        {tx.type === 'INCOME' ? '+' : tx.type === 'EXPENSE' ? '-' : ''}{formatLKR(tx.amount)}
      </span>
      <div className="relative">
        <Button variant="ghost" size="icon" aria-label="Actions" onClick={() => setMenu(!menu)} onBlur={() => window.setTimeout(() => setMenu(false), 150)}>
          <MoreVertical className="h-4 w-4" />
        </Button>
        {menu && (
          <div role="menu" className="card absolute right-0 top-10 z-20 w-48 p-1 text-sm">
            <MenuItem icon={<Pencil className="h-4 w-4" />} label="Edit" onClick={act(onEdit)} />
            {tx.type === 'EXPENSE' && <MenuItem icon={<Receipt className="h-4 w-4" />} label={tx.hasReceipt ? 'View receipt' : 'Attach receipt'} onClick={act(onReceipt)} />}
            {tx.type === 'EXPENSE' && <MenuItem icon={<Star className="h-4 w-4" />} label="Add to quick-add" onClick={act(onFavourite)} />}
            <MenuItem icon={<Trash2 className="h-4 w-4" />} label="Delete" onClick={act(onDelete)} danger />
          </div>
        )}
      </div>
    </div>
  );
}

function MenuItem({ icon, label, onClick, danger }: { icon: React.ReactNode; label: string; onClick: () => void; danger?: boolean }) {
  return (
    <button type="button" role="menuitem" onMouseDown={(e) => e.preventDefault()} onClick={onClick}
            className={cn('flex w-full items-center gap-2 rounded-lg px-3 py-2 hover:bg-surface-2', danger && 'text-danger')}>
      {icon}{label}
    </button>
  );
}
