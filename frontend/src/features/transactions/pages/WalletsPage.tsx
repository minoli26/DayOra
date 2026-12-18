import { useState } from 'react';
import { useMutation } from '@tanstack/react-query';
import { Archive, ArrowLeftRight, Banknote, Building2, CreditCard, PiggyBank, Plus, Smartphone, Trash2 } from 'lucide-react';
import { Badge, Button, Card, ConfirmDialog, ErrorBanner, Input, Modal, PageHeader, Select, Spinner, StatCard } from '@/components/ui';
import { formatLKR } from '@/lib/format';
import { invalidateFinance } from '@/lib/queryClient';
import { txApi, type Wallet, type WalletType } from '../api';
import { useWallets } from '../hooks';

const ICONS: Record<WalletType, typeof Banknote> = { CASH: Banknote, BANK: Building2, EWALLET: Smartphone, CREDIT_CARD: CreditCard, SAVINGS: PiggyBank };
const LABELS: Record<WalletType, string> = { CASH: 'Cash', BANK: 'Bank account', EWALLET: 'e-Wallet', CREDIT_CARD: 'Credit card', SAVINGS: 'Savings account' };

/** E02-07: wallets with live balances; transfers move money without counting as income or expense. */
export function WalletsPage() {
  const { data, isLoading } = useWallets();
  const [adding, setAdding] = useState(false);
  const [transfer, setTransfer] = useState(false);
  const archive = useMutation({
    mutationFn: ({ id, archived }: { id: string; archived: boolean }) => txApi.updateWallet(id, { archived }),
    onSuccess: invalidateFinance,
  });
  const [deleting, setDeleting] = useState<Wallet | null>(null);
  const remove = useMutation({
    mutationFn: (id: string) => txApi.deleteWallet(id),
    onSuccess: async () => { await invalidateFinance(); setDeleting(null); },
  });

  if (isLoading || !data) return <Spinner />;

  return (
    <div>
      <PageHeader title="Wallets" description="Cash, bank and e-wallets. Your total balance is the sum of all of them."
                  actions={<>
                    <Button variant="secondary" icon={<ArrowLeftRight className="h-4 w-4" />} onClick={() => setTransfer(true)}
                            disabled={data.wallets.filter((w) => !w.archived).length < 2}>Transfer</Button>
                    <Button icon={<Plus className="h-4 w-4" />} onClick={() => setAdding(true)}>Add wallet</Button>
                  </>} />
      <div className="mb-4 max-w-xs">
        <StatCard label="Total balance" value={formatLKR(data.totalBalance)} tone={data.totalBalance < 0 ? 'danger' : 'default'} />
      </div>
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
        {data.wallets.map((w) => {
          const Icon = ICONS[w.type];
          return (
            <Card key={w.id} className={w.archived ? 'opacity-60' : ''}>
              <div className="flex items-center gap-3">
                <span className="flex h-10 w-10 items-center justify-center rounded-xl bg-brand/10 text-brand"><Icon className="h-5 w-5" /></span>
                <div className="flex-1">
                  <p className="font-medium">{w.name}</p>
                  <p className="text-xs text-muted">{LABELS[w.type]}</p>
                </div>
                {w.archived && <Badge>Archived</Badge>}
              </div>
              <p className={`mt-4 text-2xl font-semibold ${w.balance < 0 ? 'text-danger' : ''}`}>{formatLKR(w.balance)}</p>
              <div className="mt-3 flex justify-end gap-1">
                <Button variant="ghost" size="sm" icon={<Trash2 className="h-4 w-4" />} onClick={() => { remove.reset(); setDeleting(w); }}>
                  Delete
                </Button>
                <Button variant="ghost" size="sm" icon={<Archive className="h-4 w-4" />}
                        onClick={() => archive.mutate({ id: w.id, archived: !w.archived })}>
                  {w.archived ? 'Restore' : 'Archive'}
                </Button>
              </div>
            </Card>
          );
        })}
      </div>
      <AddWalletModal open={adding} onClose={() => setAdding(false)} />
      <TransferModal open={transfer} onClose={() => setTransfer(false)} />
      <ConfirmDialog open={deleting !== null} title={`Delete "${deleting?.name ?? ''}"?`} loading={remove.isPending}
                     message={<div className="space-y-3">
                       <p>Only a wallet you never used can be deleted. If it has transactions, archive it instead - that hides it but keeps your history.</p>
                       <ErrorBanner error={remove.error} />
                     </div>}
                     onConfirm={() => deleting && remove.mutate(deleting.id)} onCancel={() => setDeleting(null)} />
    </div>
  );
}

function AddWalletModal({ open, onClose }: { open: boolean; onClose: () => void }) {
  const [name, setName] = useState('');
  const [type, setType] = useState<WalletType>('BANK');
  const [opening, setOpening] = useState('0');
  const save = useMutation({
    mutationFn: () => txApi.createWallet({ name: name.trim(), type, openingBalance: Number(opening || 0) }),
    onSuccess: async () => { await invalidateFinance(); setName(''); setOpening('0'); onClose(); },
  });
  return (
    <Modal open={open} onClose={onClose} title="Add wallet"
           footer={<><Button variant="secondary" onClick={onClose}>Cancel</Button>
             <Button onClick={() => save.mutate()} disabled={!name.trim()} loading={save.isPending}>Add</Button></>}>
      <div className="flex flex-col gap-4">
        <ErrorBanner error={save.error} />
        <Input label="Name" value={name} onChange={(e) => setName(e.target.value)} placeholder="e.g. BOC savings, eZ Cash" />
        <Select label="Type" value={type} onChange={(e) => setType(e.target.value as WalletType)}>
          {Object.entries(LABELS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
        </Select>
        <Input label="Current balance (Rs.)" type="number" value={opening} onChange={(e) => setOpening(e.target.value)}
               hint={type === 'CREDIT_CARD' ? 'If you owe money on the card, enter it as a minus amount, e.g. -12000.' : undefined} />
      </div>
    </Modal>
  );
}

function TransferModal({ open, onClose }: { open: boolean; onClose: () => void }) {
  const { data } = useWallets();
  const wallets = data?.wallets.filter((w) => !w.archived) ?? [];
  const [from, setFrom] = useState('');
  const [to, setTo] = useState('');
  const [amount, setAmount] = useState('');
  const [note, setNote] = useState('');
  const save = useMutation({
    mutationFn: () => txApi.transfer({ fromWalletId: from || wallets[0]?.id, toWalletId: to, amount: Number(amount), note: note || undefined }),
    onSuccess: async () => { await invalidateFinance(); setAmount(''); setNote(''); onClose(); },
  });
  const fromId = from || wallets[0]?.id;
  const invalid = !to || to === fromId || !(Number(amount) > 0);
  return (
    <Modal open={open} onClose={onClose} title="Transfer between wallets" description="Moving money is not an expense or income."
           footer={<><Button variant="secondary" onClick={onClose}>Cancel</Button>
             <Button onClick={() => save.mutate()} disabled={invalid} loading={save.isPending}>Transfer</Button></>}>
      <div className="flex flex-col gap-4">
        <ErrorBanner error={save.error} />
        <div className="grid grid-cols-2 gap-3">
          <Select label="From" value={fromId} onChange={(e) => setFrom(e.target.value)}>
            {wallets.map((w) => <option key={w.id} value={w.id}>{w.name} ({formatLKR(w.balance)})</option>)}
          </Select>
          <Select label="To" value={to} onChange={(e) => setTo(e.target.value)} error={to && to === fromId ? 'Choose a different wallet' : undefined}>
            <option value="">Choose</option>
            {wallets.map((w) => <option key={w.id} value={w.id}>{w.name}</option>)}
          </Select>
        </div>
        <Input label="Amount (Rs.)" type="number" min="0" step="0.01" value={amount} onChange={(e) => setAmount(e.target.value)} />
        <Input label="Note" value={note} onChange={(e) => setNote(e.target.value)} placeholder="e.g. ATM withdrawal" />
      </div>
    </Modal>
  );
}
