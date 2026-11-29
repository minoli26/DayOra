import { useEffect, useState } from 'react';
import { useMutation } from '@tanstack/react-query';
import { Button, ErrorBanner, Input, Modal, Segmented, Select } from '@/components/ui';
import { ApiError } from '@/lib/api';
import { invalidateFinance } from '@/lib/queryClient';
import { isoToLocalInput, localInputToIso } from '@/lib/format';
import { txApi, type IncomeType, type PaymentMethod, type Transaction, type TransactionRequest, type TxType } from '../api';
import { useCategories, useWallets } from '../hooks';
import { INCOME_LABELS, PAYMENT_LABELS, validateTransaction } from '../utils';
import { CategorySelect } from './CategorySelect';

interface FormState {
  type: TxType;
  amount: string;
  categoryId: string;
  walletId: string;
  toWalletId: string;
  paymentMethod: PaymentMethod;
  incomeType: IncomeType | '';
  occurredAt: string;
  note: string;
  merchant: string;
}

function initial(tx?: Transaction | null, type: TxType = 'EXPENSE'): FormState {
  return {
    type: tx?.type ?? type,
    amount: tx ? String(tx.amount) : '',
    categoryId: tx?.categoryId ?? '',
    walletId: tx?.walletId ?? '',
    toWalletId: tx?.toWalletId ?? '',
    paymentMethod: tx?.paymentMethod ?? 'CASH',
    incomeType: tx?.incomeType ?? '',
    occurredAt: isoToLocalInput(tx?.occurredAt ?? new Date()),
    note: tx?.note ?? '',
    merchant: tx?.merchant ?? '',
  };
}

/** Add or edit an expense, income or transfer (E02-01, E02-02, E02-05, E02-07). */
export function TransactionForm({ open, onClose, transaction, defaultType = 'EXPENSE' }: {
  open: boolean;
  onClose: () => void;
  transaction?: Transaction | null;
  defaultType?: TxType;
}) {
  const { data: tree = [] } = useCategories();
  const { data: walletSummary } = useWallets();
  const wallets = (walletSummary?.wallets ?? []).filter((w) => !w.archived || w.id === transaction?.walletId);
  const [form, setForm] = useState<FormState>(() => initial(transaction, defaultType));
  const [errors, setErrors] = useState<Record<string, string>>({});

  useEffect(() => {
    if (open) {
      setForm(initial(transaction, defaultType));
      setErrors({});
    }
  }, [open, transaction, defaultType]);

  const mutation = useMutation({
    mutationFn: (req: TransactionRequest) => (transaction ? txApi.update(transaction.id, req) : txApi.create(req)),
    onSuccess: async () => {
      await invalidateFinance();
      onClose();
    },
    onError: (err) => {
      if (err instanceof ApiError) {
        if (err.fieldErrors.length) setErrors(err.fieldMap());
        else if (err.code === 'SUBCATEGORY_REQUIRED' || err.code === 'CATEGORY_REQUIRED') setErrors({ categoryId: err.message });
      }
    },
  });

  const set = <K extends keyof FormState>(k: K, v: FormState[K]) => setForm((f) => ({ ...f, [k]: v }));

  function submit(e: React.FormEvent) {
    e.preventDefault();
    const req: TransactionRequest = {
      type: form.type,
      amount: Number(form.amount),
      walletId: form.walletId || wallets[0]?.id || null,
      toWalletId: form.type === 'TRANSFER' ? form.toWalletId || null : null,
      categoryId: form.type === 'EXPENSE' ? form.categoryId || null : null,
      paymentMethod: form.paymentMethod,
      incomeType: form.type === 'INCOME' ? (form.incomeType || null) : null,
      occurredAt: localInputToIso(form.occurredAt),
      note: form.note.trim() || undefined,
      merchant: form.merchant.trim() || undefined,
    };
    const v = validateTransaction(req);
    setErrors(v);
    if (Object.keys(v).length === 0) mutation.mutate(req);
  }

  const title = transaction ? 'Edit transaction' : { EXPENSE: 'Add expense', INCOME: 'Add income', TRANSFER: 'Transfer money' }[form.type];

  return (
    <Modal open={open} onClose={onClose} title={title}
           footer={<>
             <Button variant="secondary" onClick={onClose}>Cancel</Button>
             <Button type="submit" form="tx-form" loading={mutation.isPending}>{transaction ? 'Save' : 'Add'}</Button>
           </>}>
      <form id="tx-form" onSubmit={submit} className="flex flex-col gap-4" noValidate>
        {!transaction && (
          <Segmented<TxType> label="Type" value={form.type} onChange={(t) => set('type', t)}
                             options={[{ value: 'EXPENSE', label: 'Expense' }, { value: 'INCOME', label: 'Income' }, { value: 'TRANSFER', label: 'Transfer' }]} />
        )}
        {mutation.error && !(mutation.error instanceof ApiError && (mutation.error.fieldErrors.length || mutation.error.code.includes('CATEGORY'))) && (
          <ErrorBanner error={mutation.error} />
        )}
        <Input label="Amount (Rs.)" type="number" inputMode="decimal" min="0" step="0.01" value={form.amount}
               onChange={(e) => set('amount', e.target.value)} error={errors.amount} autoFocus />

        {form.type === 'EXPENSE' && (
          <CategorySelect tree={tree} value={form.categoryId} onChange={(id) => set('categoryId', id)} error={errors.categoryId} />
        )}
        {form.type === 'INCOME' && (
          <Select label="Income type" value={form.incomeType} onChange={(e) => set('incomeType', e.target.value as IncomeType)}
                  error={errors.incomeType}>
            <option value="">Choose the income type</option>
            {Object.entries(INCOME_LABELS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
          </Select>
        )}

        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <Select label={form.type === 'TRANSFER' ? 'From wallet' : 'Wallet'} value={form.walletId || wallets[0]?.id || ''}
                  onChange={(e) => set('walletId', e.target.value)}>
            {wallets.map((w) => <option key={w.id} value={w.id}>{w.name}</option>)}
          </Select>
          {form.type === 'TRANSFER' ? (
            <Select label="To wallet" value={form.toWalletId} onChange={(e) => set('toWalletId', e.target.value)} error={errors.toWalletId}>
              <option value="">Choose a wallet</option>
              {wallets.map((w) => <option key={w.id} value={w.id}>{w.name}</option>)}
            </Select>
          ) : (
            <Select label="Payment method" value={form.paymentMethod} onChange={(e) => set('paymentMethod', e.target.value as PaymentMethod)}>
              {Object.entries(PAYMENT_LABELS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
            </Select>
          )}
        </div>

        <Input label="Date and time" type="datetime-local" value={form.occurredAt} onChange={(e) => set('occurredAt', e.target.value)} />
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <Input label="Note" value={form.note} onChange={(e) => set('note', e.target.value)} placeholder="e.g. lunch with friends" maxLength={500} />
          {form.type !== 'TRANSFER' && (
            <Input label="Merchant / shop" value={form.merchant} onChange={(e) => set('merchant', e.target.value)} placeholder="e.g. PickMe, Keells" maxLength={120} />
          )}
        </div>
      </form>
    </Modal>
  );
}
