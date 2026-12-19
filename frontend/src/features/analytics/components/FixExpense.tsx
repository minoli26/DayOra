import { useState, type FormEvent } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import type { SlotProps } from '@/app/registry';
import { Button, ErrorBanner, Input, Spinner } from '@/components/ui';
import { insightApi } from '@/features/insights/api';
import { txApi, type Transaction } from '@/features/transactions/api';
import { CategorySelect } from '@/features/transactions/components/CategorySelect';
import { useCategories } from '@/features/transactions/hooks';
import { invalidateFinance } from '@/lib/queryClient';
import { useInsight } from '../useInsight';

/** Lets the user correct the amount or category of an unusual expense without leaving the insight (E23-01). */
export function FixExpense({ moduleId }: SlotProps) {
  const insight = useInsight(moduleId);
  const [open, setOpen] = useState(false);
  if (!insight || insight.resolved || insight.status === 'ACTED' || insight.status === 'DISMISSED') return null;
  if (!open) return <Button className="mt-3" size="sm" variant="secondary" onClick={() => setOpen(true)}>No, correct it</Button>;
  return <Loader insightId={insight.id} transactionId={String(insight.snapshot.transactionId)} onClose={() => setOpen(false)} />;
}

function Loader({ insightId, transactionId, onClose }: { insightId: string; transactionId: string; onClose: () => void }) {
  const { data, error } = useQuery({ queryKey: ['transactions', 'one', transactionId], queryFn: () => txApi.get(transactionId) });
  if (error) return <ErrorBanner error={error} />;
  return data ? <Form insightId={insightId} tx={data} onClose={onClose} /> : <Spinner />;
}

function Form({ insightId, tx, onClose }: { insightId: string; tx: Transaction; onClose: () => void }) {
  const qc = useQueryClient();
  const { data: tree = [] } = useCategories();
  const [amount, setAmount] = useState(String(tx.amount));
  const [categoryId, setCategoryId] = useState(tx.categoryId ?? '');
  const save = useMutation({
    mutationFn: async () => {
      await txApi.update(tx.id, {
        type: tx.type, amount: Number(amount), walletId: tx.walletId, categoryId, paymentMethod: tx.paymentMethod,
        occurredAt: tx.occurredAt, note: tx.note ?? undefined, merchant: tx.merchant ?? undefined,
      });
      await insightApi.act(insightId);
    },
    onSuccess: () => Promise.all([invalidateFinance(), qc.invalidateQueries({ queryKey: ['insights'] })]),
  });
  const submit = (e: FormEvent) => { e.preventDefault(); save.mutate(); };
  return (
    <form onSubmit={submit} aria-label="Correct this expense" className="mt-3 grid gap-3 rounded-xl border border-border p-3 sm:grid-cols-2">
      <Input label="Amount (Rs.)" type="number" min="0.01" step="0.01" required value={amount} onChange={(e) => setAmount(e.target.value)} />
      <CategorySelect tree={tree} value={categoryId} onChange={setCategoryId} />
      <div className="flex gap-2 sm:col-span-2">
        <Button type="submit" size="sm" loading={save.isPending} disabled={!categoryId}>Save correction</Button>
        <Button size="sm" variant="ghost" onClick={onClose}>Cancel</Button>
      </div>
      <ErrorBanner error={save.error} />
    </form>
  );
}
