import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Link } from 'react-router-dom';
import { ShoppingCart, Trash2, Undo2 } from 'lucide-react';
import { Button, Card, CardHeader, ConfirmDialog, EmptyState, ErrorBanner, Input, Modal, PageHeader, Select, Spinner, Toggle } from '@/components/ui';
import { formatLKR } from '@/lib/format';
import { invalidateFinance } from '@/lib/queryClient';
import { KIND_LABEL, personalApi, type ShoppingItem, type ShoppingKind } from '../api';

/** Ask for the price when an item is ticked; record it as an expense by default (E17-05). */
function BuyModal({ item, onClose }: { item: ShoppingItem | null; onClose: () => void }) {
  const qc = useQueryClient();
  const [price, setPrice] = useState('');
  const [record, setRecord] = useState(true);
  const [key, setKey] = useState<string | null>(null);
  if ((item?.id ?? null) !== key) { setKey(item?.id ?? null); setPrice(item?.estimatedPrice != null ? String(item.estimatedPrice) : ''); setRecord(true); }
  const buy = useMutation({
    mutationFn: () => personalApi.buy(item!.id, { price: price ? Number(price) : null, recordExpense: record }),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['personal', 'shopping'] }); void invalidateFinance(); onClose(); },
  });
  const priceBad = price !== '' && !(Number(price) > 0);
  return (
    <Modal open={item !== null} onClose={onClose} size="sm" title={`Bought ${item?.name ?? ''}`}
           footer={<><Button variant="secondary" onClick={onClose}>Cancel</Button>
             <Button onClick={() => buy.mutate()} disabled={priceBad || (record && !price)} loading={buy.isPending}>{record ? 'Save expense' : 'Mark bought'}</Button></>}>
      <div className="flex flex-col gap-4">
        <ErrorBanner error={buy.error} />
        <Input label="Price paid (Rs.)" type="number" min="0.01" step="0.01" value={price} onChange={(e) => setPrice(e.target.value)} error={priceBad ? 'More than 0' : undefined} autoFocus />
        <Toggle checked={record} onChange={setRecord} label="Record as an expense"
                description={item?.kind === 'GROCERY' ? 'Saved under Food in your default wallet' : 'Saved under Shopping in your default wallet'} />
      </div>
    </Modal>
  );
}

/** E17-05: a shopping list whose ticked items become expenses. */
export function ShoppingPage() {
  const qc = useQueryClient();
  const items = useQuery({ queryKey: ['personal', 'shopping'], queryFn: personalApi.shopping });
  const [form, setForm] = useState({ name: '', quantity: '', kind: 'GROCERY' as ShoppingKind, estimate: '' });
  const [buying, setBuying] = useState<ShoppingItem | null>(null);
  const [clearing, setClearing] = useState(false);
  const refresh = () => qc.invalidateQueries({ queryKey: ['personal', 'shopping'] });
  const add = useMutation({
    mutationFn: () => personalApi.addItem({ name: form.name.trim(), quantity: form.quantity || undefined, kind: form.kind, estimatedPrice: form.estimate ? Number(form.estimate) : null }),
    onSuccess: () => { setForm({ ...form, name: '', quantity: '', estimate: '' }); refresh(); },
  });
  const remove = useMutation({ mutationFn: (id: string) => personalApi.removeItem(id), onSuccess: refresh });
  const unbuy = useMutation({ mutationFn: (id: string) => personalApi.unbuy(id), onSuccess: () => { refresh(); void invalidateFinance(); } });
  const clear = useMutation({ mutationFn: personalApi.clearBought, onSuccess: () => { setClearing(false); refresh(); } });
  const open = (items.data ?? []).filter((i) => !i.bought);
  const bought = (items.data ?? []).filter((i) => i.bought);
  const estimate = open.reduce((s, i) => s + (i.estimatedPrice ?? 0), 0);
  return (
    <div>
      <PageHeader title="Shopping list" description="Tick an item when you buy it and DayOra records the expense for you." />
      <Card className="mb-6 p-5">
        <form className="grid items-end gap-3 md:grid-cols-[2fr_1fr_1.3fr_1fr_auto]" onSubmit={(e) => { e.preventDefault(); if (form.name.trim()) add.mutate(); }}>
          <Input label="Item" value={form.name} maxLength={100} onChange={(e) => setForm({ ...form, name: e.target.value })} placeholder="Rice 5 kg" />
          <Input label="Quantity" value={form.quantity} maxLength={30} onChange={(e) => setForm({ ...form, quantity: e.target.value })} placeholder="1" />
          <Select label="Type" value={form.kind} onChange={(e) => setForm({ ...form, kind: e.target.value as ShoppingKind })}>
            {(Object.keys(KIND_LABEL) as ShoppingKind[]).map((k) => <option key={k} value={k}>{KIND_LABEL[k]}</option>)}
          </Select>
          <Input label="Est. price" type="number" min="0" value={form.estimate} onChange={(e) => setForm({ ...form, estimate: e.target.value })} />
          <Button type="submit" disabled={!form.name.trim()} loading={add.isPending}>Add</Button>
        </form>
        <ErrorBanner error={add.error} />
      </Card>
      <ErrorBanner error={items.error ?? remove.error ?? unbuy.error} />
      {items.isLoading ? <Spinner /> : (
        <div className="grid gap-4 lg:grid-cols-2">
          <Card className="p-5">
            <CardHeader title="To buy" subtitle={estimate > 0 ? `About ${formatLKR(estimate)}` : undefined} icon={<ShoppingCart className="h-5 w-5" />} />
            {open.length === 0 ? <EmptyState title="List is empty" description="Add what you need before your next shop." /> : (
              <ul className="flex flex-col gap-1">
                {open.map((i) => (
                  <li key={i.id} className="flex items-center gap-3 py-1.5">
                    <input type="checkbox" aria-label={`Bought ${i.name}`} checked={false} onChange={() => setBuying(i)} />
                    <span className="min-w-0 flex-1"><span className="font-medium">{i.name}</span>{i.quantity && <span className="text-muted"> x {i.quantity}</span>}
                      <span className="block text-xs text-muted">{KIND_LABEL[i.kind]}{i.estimatedPrice != null ? ` - about ${formatLKR(i.estimatedPrice)}` : ''}</span></span>
                    <Button variant="ghost" size="icon" aria-label={`Remove ${i.name}`} onClick={() => remove.mutate(i.id)}><Trash2 className="h-4 w-4" /></Button>
                  </li>
                ))}
              </ul>
            )}
          </Card>
          <Card className="p-5">
            <CardHeader title="Bought" action={bought.length > 0 ? <Button variant="ghost" size="sm" onClick={() => setClearing(true)}>Clear</Button> : undefined} />
            {bought.length === 0 ? <p className="text-sm text-muted">Nothing bought yet.</p> : (
              <ul className="flex flex-col gap-1">
                {bought.map((i) => (
                  <li key={i.id} className="flex items-center gap-3 py-1.5 text-sm">
                    <span className="min-w-0 flex-1"><span className="text-muted line-through">{i.name}</span>
                      <span className="block text-xs text-muted">{i.price != null ? formatLKR(i.price) : 'No price'}{i.transactionId ? <> - <Link to="/transactions" className="text-brand">expense in {i.categoryName}</Link></> : ''}</span></span>
                    <Button variant="ghost" size="icon" aria-label={`Undo ${i.name}`} onClick={() => unbuy.mutate(i.id)}><Undo2 className="h-4 w-4" /></Button>
                  </li>
                ))}
              </ul>
            )}
          </Card>
        </div>
      )}
      <BuyModal item={buying} onClose={() => setBuying(null)} />
      <ConfirmDialog open={clearing} title="Clear bought items?" message="The items leave the list. Recorded expenses stay." confirmLabel="Clear" loading={clear.isPending}
                     onCancel={() => setClearing(false)} onConfirm={() => clear.mutate()} />
    </div>
  );
}
