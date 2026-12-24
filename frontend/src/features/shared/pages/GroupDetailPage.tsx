import { useMemo, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft, ArrowRight, HandCoins, Info, LogOut, Plus, Receipt, UserPlus } from 'lucide-react';
import { Badge, Button, Card, CardHeader, EmptyState, ErrorBanner, Input, Modal, Segmented, Select, Spinner } from '@/components/ui';
import { formatDate, formatLKR } from '@/lib/format';
import { invalidateFinance } from '@/lib/queryClient';
import { useAuthStore } from '@/stores/authStore';
import { useCategories } from '@/features/transactions/hooks';
import { CategorySelect } from '@/features/transactions/components/CategorySelect';
import { sharedApi, type GroupDetail, type Member, type SharedExpense, type SplitType } from '../api';
import { balanceText, equalShare, splitRemainder } from '../utils';

/** E06-02 / E06-03: split bills, balances, simplified debts and settle-up. */
export function GroupDetailPage() {
  const { id = '' } = useParams();
  const navigate = useNavigate();
  const qc = useQueryClient();
  const me = useAuthStore((s) => s.user?.id);
  const { data: group, isLoading, error } = useQuery({ queryKey: ['groups', id], queryFn: () => sharedApi.detail(id) });
  const [adding, setAdding] = useState(false);
  const [settling, setSettling] = useState<{ to?: string; amount?: number } | null>(null);
  const [inviting, setInviting] = useState(false);
  const [recording, setRecording] = useState<SharedExpense | null>(null);
  const leave = useMutation({
    mutationFn: () => sharedApi.leave(id),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['groups'] }); navigate('/groups'); },
  });

  if (isLoading) return <Spinner />;
  if (error || !group) return <ErrorBanner error={error ?? new Error('Group not found')} />;
  const active = group.members.filter((m) => m.status === 'ACTIVE');
  const mine = balanceText(group.myBalance);

  return (
    <div>
      <Link to="/groups" className="mb-3 inline-flex items-center gap-1 text-sm text-muted hover:text-fg"><ArrowLeft className="h-4 w-4" /> Groups</Link>
      <div className="mb-5 flex flex-col gap-3 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <h1 className="text-2xl font-semibold tracking-tight">{group.name}</h1>
          <p className="mt-1 text-sm">
            <Badge tone={mine.tone}>{mine.text}</Badge>
            {mine.tone !== 'neutral' && <span className="ml-2 font-semibold">{formatLKR(Math.abs(group.myBalance))}</span>}
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          <Button variant="secondary" icon={<HandCoins className="h-4 w-4" />} onClick={() => setSettling({})}>Settle up</Button>
          <Button icon={<Plus className="h-4 w-4" />} onClick={() => setAdding(true)}>Add shared bill</Button>
        </div>
      </div>

      {group.myBalance > 0 && (
        <p role="note" className="mb-4 flex items-start gap-2 rounded-2xl border border-border bg-surface px-4 py-3 text-sm">
          <Info className="mt-0.5 h-4 w-4 shrink-0 text-brand" aria-hidden />
          <span>
            You paid <b>{formatLKR(group.myBalance)}</b> for the others. DayOra counts only your own share as your expense, so your wallet
            and safe-to-spend still include this amount until they pay you back.
          </span>
        </p>
      )}

      <div className="grid gap-4 lg:grid-cols-3">
        <div className="flex flex-col gap-4 lg:col-span-2">
          <Card>
            <CardHeader title="Who owes whom" subtitle="Simplified so everyone makes as few payments as possible." />
            {group.simplifiedDebts.length === 0 ? <p className="text-sm text-muted">Everyone is settled up.</p> : (
              <ul className="flex flex-col gap-2">
                {group.simplifiedDebts.map((d) => (
                  <li key={`${d.fromUserId}-${d.toUserId}`} className="flex flex-wrap items-center gap-2 text-sm">
                    <span className="font-medium">{d.fromUserId === me ? 'You' : d.fromName}</span>
                    <ArrowRight className="h-4 w-4 text-muted" />
                    <span className="font-medium">{d.toUserId === me ? 'you' : d.toName}</span>
                    <span className="ml-auto font-semibold">{formatLKR(d.amount)}</span>
                    {d.fromUserId === me && <Button size="sm" variant="secondary" onClick={() => setSettling({ to: d.toUserId, amount: d.amount })}>Pay</Button>}
                  </li>
                ))}
              </ul>
            )}
          </Card>

          <Card className="p-0 sm:p-0">
            <div className="border-b border-border px-5 py-4 font-semibold">Shared bills</div>
            {group.expenses.length === 0 ? (
              <div className="p-5"><EmptyState icon={<Receipt className="h-7 w-7" />} title="No shared bills yet" description="Add the electricity bill or a group meal." /></div>
            ) : (
              <ul className="divide-y divide-border">
                {group.expenses.map((e) => {
                  const myShare = e.shares.find((s) => s.userId === me);
                  return (
                    <li key={e.id} className="px-5 py-3">
                      <div className="flex items-start gap-3">
                        <div className="min-w-0 flex-1">
                          <p className="font-medium">{e.description}</p>
                          <p className="text-xs text-muted">{formatDate(e.date)} - paid by {e.paidBy === me ? 'you' : e.paidByName} - {e.splitType.toLowerCase()} split</p>
                        </div>
                        <span className="font-semibold">{formatLKR(e.amount)}</span>
                      </div>
                      <div className="mt-2 flex flex-wrap gap-2 text-xs">
                        {e.shares.map((s) => (
                          <Badge key={s.shareId} tone={s.userId === me ? 'brand' : 'neutral'}>{s.userId === me ? 'You' : s.name}: {formatLKR(s.amount)}</Badge>
                        ))}
                        {myShare && !myShare.recordedAsExpense && myShare.amount > 0 && (
                          <button type="button" className="text-brand" onClick={() => setRecording(e)}>Add my share to my expenses</button>
                        )}
                        {myShare?.recordedAsExpense && <span className="text-success">In your expenses</span>}
                      </div>
                    </li>
                  );
                })}
              </ul>
            )}
          </Card>

          {group.settlements.length > 0 && (
            <Card>
              <CardHeader title="Settlements" />
              <ul className="divide-y divide-border text-sm">
                {group.settlements.map((s) => (
                  <li key={s.id} className="flex justify-between py-2">
                    <span>{s.fromUserId === me ? 'You' : s.fromName} paid {s.toUserId === me ? 'you' : s.toName} <span className="text-muted">- {formatDate(s.date)}</span></span>
                    <span className="font-medium">{formatLKR(s.amount)}</span>
                  </li>
                ))}
              </ul>
            </Card>
          )}
        </div>

        <Card>
          <CardHeader title="Members" action={<Button size="sm" variant="ghost" icon={<UserPlus className="h-4 w-4" />} onClick={() => setInviting(true)}>Invite</Button>} />
          <ul className="flex flex-col gap-3">
            {group.members.filter((m) => m.status !== 'LEFT').map((m) => <MemberRow key={m.memberId} m={m} me={me} />)}
          </ul>
          <Button variant="ghost" size="sm" className="mt-4 text-danger" icon={<LogOut className="h-4 w-4" />} onClick={() => leave.mutate()} loading={leave.isPending}>
            Leave group
          </Button>
          <ErrorBanner error={leave.error} />
        </Card>
      </div>

      <AddSharedBillModal open={adding} group={group} members={active} me={me} onClose={() => setAdding(false)} />
      <SettleModal state={settling} group={group} members={active} me={me} onClose={() => setSettling(null)} />
      <InviteModal open={inviting} groupId={group.id} onClose={() => setInviting(false)} />
      <RecordShareModal expense={recording} groupId={group.id} onClose={() => setRecording(null)} />
    </div>
  );
}

function MemberRow({ m, me }: { m: Member; me?: string }) {
  const b = balanceText(m.balance);
  return (
    <li className="flex items-center gap-2 text-sm">
      <span className="flex h-8 w-8 items-center justify-center rounded-full bg-surface-2 text-xs font-semibold">{(m.name ?? m.email)[0].toUpperCase()}</span>
      <div className="min-w-0 flex-1">
        <p className="truncate font-medium">{m.userId === me ? 'You' : m.name ?? m.email}</p>
        {m.status === 'INVITED' ? <p className="text-xs text-muted">Invited - {m.email}</p>
          : <p className={`text-xs ${b.tone === 'success' ? 'text-success' : b.tone === 'danger' ? 'text-danger' : 'text-muted'}`}>
            {b.tone === 'success' ? `Gets back ${formatLKR(m.balance)}` : b.tone === 'danger' ? `Owes ${formatLKR(-m.balance)}` : 'Settled'}
          </p>}
      </div>
      {m.status === 'INVITED' && <Badge>Pending</Badge>}
    </li>
  );
}

function AddSharedBillModal({ open, group, members, me, onClose }: { open: boolean; group: GroupDetail; members: Member[]; me?: string; onClose: () => void }) {
  const qc = useQueryClient();
  const { data: tree = [] } = useCategories();
  const [description, setDescription] = useState('');
  const [amount, setAmount] = useState('');
  const [paidBy, setPaidBy] = useState(me ?? '');
  const [type, setType] = useState<SplitType>('EQUAL');
  const [included, setIncluded] = useState<Record<string, boolean>>({});
  const [values, setValues] = useState<Record<string, string>>({});
  const [categoryId, setCategoryId] = useState('');
  const total = Number(amount) || 0;
  const people = members.filter((m) => included[m.userId!] ?? true);
  const remainder = useMemo(() => splitRemainder(type, total, people.map((m) => Number(values[m.userId!] ?? 0))), [type, total, people, values]);

  const save = useMutation({
    mutationFn: () => sharedApi.addExpense(group.id, {
      description: description.trim(),
      amount: total,
      paidBy: paidBy || me,
      splitType: type,
      participants: type === 'EQUAL' ? people.map((m) => m.userId!) : undefined,
      shares: type === 'EQUAL' ? undefined : people.map((m) => ({
        userId: m.userId!, [type === 'AMOUNT' ? 'amount' : 'percent']: Number(values[m.userId!] ?? 0),
      })),
      categoryId: categoryId || null,
    }),
    onSuccess: async (g) => {
      qc.setQueryData(['groups', group.id], g);
      qc.invalidateQueries({ queryKey: ['groups'] });
      if (categoryId) await invalidateFinance();
      setDescription(''); setAmount(''); setValues({}); setCategoryId('');
      onClose();
    },
  });
  const valid = description.trim() && total > 0 && people.length > 0 && (type === 'EQUAL' || remainder === 0);

  return (
    <Modal open={open} onClose={onClose} size="lg" title="Add shared bill"
           footer={<><Button variant="secondary" onClick={onClose}>Cancel</Button>
             <Button onClick={() => save.mutate()} disabled={!valid} loading={save.isPending}>Add</Button></>}>
      <div className="flex flex-col gap-4">
        <ErrorBanner error={save.error} />
        <div className="grid gap-4 sm:grid-cols-2">
          <Input label="What was it?" value={description} onChange={(e) => setDescription(e.target.value)} placeholder="e.g. Electricity bill" />
          <Input label="Total (Rs.)" type="number" min="0" value={amount} onChange={(e) => setAmount(e.target.value)} />
          <Select label="Paid by" value={paidBy} onChange={(e) => setPaidBy(e.target.value)}>
            {members.map((m) => <option key={m.userId} value={m.userId!}>{m.userId === me ? 'You' : m.name}</option>)}
          </Select>
          <div>
            <p className="label">Split</p>
            <Segmented<SplitType> label="Split type" value={type} onChange={setType}
                                  options={[{ value: 'EQUAL', label: 'Equally' }, { value: 'AMOUNT', label: 'By amount' }, { value: 'PERCENT', label: 'By %' }]} />
          </div>
        </div>
        <div className="rounded-xl border border-border">
          {members.map((m) => (
            <label key={m.userId} className="flex items-center gap-3 border-b border-border px-3 py-2 last:border-0">
              <input type="checkbox" checked={included[m.userId!] ?? true} onChange={(e) => setIncluded({ ...included, [m.userId!]: e.target.checked })}
                     className="h-4 w-4 accent-[rgb(var(--brand))]" />
              <span className="flex-1 text-sm">{m.userId === me ? 'You' : m.name}</span>
              {type === 'EQUAL' ? (
                <span className="text-sm text-muted">{(included[m.userId!] ?? true) ? formatLKR(equalShare(total, people.length)) : '-'}</span>
              ) : (
                <input type="number" min="0" aria-label={`${m.name} share`} disabled={!(included[m.userId!] ?? true)}
                       value={values[m.userId!] ?? ''} onChange={(e) => setValues({ ...values, [m.userId!]: e.target.value })}
                       className="input w-28 py-1 text-right" placeholder={type === 'PERCENT' ? '%' : 'Rs.'} />
              )}
            </label>
          ))}
        </div>
        {type !== 'EQUAL' && (
          <p className={`text-sm ${remainder === 0 ? 'text-success' : 'text-danger'}`}>
            {remainder === 0 ? 'Shares add up.' : `${type === 'PERCENT' ? `${remainder}%` : formatLKR(remainder)} ${remainder > 0 ? 'still to assign' : 'too much'}`}
          </p>
        )}
        <CategorySelect tree={tree} value={categoryId} onChange={setCategoryId} label="Also record my share as my expense in (optional)" />
      </div>
    </Modal>
  );
}

function SettleModal({ state, group, members, me, onClose }: {
  state: { to?: string; amount?: number } | null; group: GroupDetail; members: Member[]; me?: string; onClose: () => void;
}) {
  const qc = useQueryClient();
  const [to, setTo] = useState('');
  const [amount, setAmount] = useState('');
  const [note, setNote] = useState('');
  const [last, setLast] = useState<typeof state>(null);
  if (state !== last) {
    setLast(state);
    setTo(state?.to ?? '');
    setAmount(state?.amount ? String(state.amount) : '');
  }
  const save = useMutation({
    mutationFn: () => sharedApi.settle(group.id, { toUserId: to, amount: Number(amount), note: note || undefined }),
    onSuccess: (g) => { qc.setQueryData(['groups', group.id], g); qc.invalidateQueries({ queryKey: ['groups'] }); setNote(''); onClose(); },
  });
  return (
    <Modal open={Boolean(state)} onClose={onClose} size="sm" title="Record a payment" description="Money you paid to a roommate to settle up."
           footer={<><Button variant="secondary" onClick={onClose}>Cancel</Button>
             <Button onClick={() => save.mutate()} disabled={!to || !(Number(amount) > 0)} loading={save.isPending}>Save</Button></>}>
      <div className="flex flex-col gap-4">
        <ErrorBanner error={save.error} />
        <Select label="I paid" value={to} onChange={(e) => setTo(e.target.value)}>
          <option value="">Choose a member</option>
          {members.filter((m) => m.userId !== me).map((m) => <option key={m.userId} value={m.userId!}>{m.name}</option>)}
        </Select>
        <Input label="Amount (Rs.)" type="number" min="0" value={amount} onChange={(e) => setAmount(e.target.value)} />
        <Input label="Note (optional)" value={note} onChange={(e) => setNote(e.target.value)} />
      </div>
    </Modal>
  );
}

function InviteModal({ open, groupId, onClose }: { open: boolean; groupId: string; onClose: () => void }) {
  const qc = useQueryClient();
  const [email, setEmail] = useState('');
  const save = useMutation({
    mutationFn: () => sharedApi.invite(groupId, email.trim()),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['groups', groupId] }); setEmail(''); onClose(); },
  });
  return (
    <Modal open={open} onClose={onClose} size="sm" title="Invite a roommate"
           footer={<><Button variant="secondary" onClick={onClose}>Cancel</Button>
             <Button onClick={() => save.mutate()} disabled={!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim())} loading={save.isPending}>Send invite</Button></>}>
      <div className="flex flex-col gap-3">
        <ErrorBanner error={save.error} />
        <Input label="Email" type="email" value={email} onChange={(e) => setEmail(e.target.value)} />
        <p className="text-xs text-muted">They see the invitation after logging in (or signing up with this email).</p>
      </div>
    </Modal>
  );
}

function RecordShareModal({ expense, groupId, onClose }: { expense: SharedExpense | null; groupId: string; onClose: () => void }) {
  const qc = useQueryClient();
  const { data: tree = [] } = useCategories();
  const [categoryId, setCategoryId] = useState('');
  const save = useMutation({
    mutationFn: () => sharedApi.recordMyShare(groupId, expense!.id, categoryId),
    onSuccess: async (g) => { qc.setQueryData(['groups', groupId], g); await invalidateFinance(); onClose(); },
  });
  return (
    <Modal open={Boolean(expense)} onClose={onClose} size="sm" title="Add my share to my expenses" description={expense?.description}
           footer={<><Button variant="secondary" onClick={onClose}>Cancel</Button>
             <Button onClick={() => save.mutate()} disabled={!categoryId} loading={save.isPending}>Add</Button></>}>
      <ErrorBanner error={save.error} />
      <CategorySelect tree={tree} value={categoryId} onChange={setCategoryId} />
    </Modal>
  );
}
