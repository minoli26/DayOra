import { useRef, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Plus, Target } from 'lucide-react';
import { Button, ConfirmDialog, EmptyState, ErrorBanner, Input, Modal, PageHeader, Spinner } from '@/components/ui';
import { uploadToPresignedUrl } from '@/lib/api';
import { formatDate, formatLKR, isoDate } from '@/lib/format';
import { goalsApi, type Goal } from '../api';
import { GoalCard } from '../components/GoalCard';

/** E05-01 .. E05-03 savings goals. */
export function GoalsPage() {
  const qc = useQueryClient();
  const { data: goals = [], isLoading, error } = useQuery({ queryKey: ['goals'], queryFn: goalsApi.list });
  const [editing, setEditing] = useState<{ goal?: Goal } | null>(null);
  const [moving, setMoving] = useState<{ goal: Goal; kind: 'CONTRIBUTE' | 'WITHDRAW' } | null>(null);
  const [history, setHistory] = useState<Goal | null>(null);
  const [imageFor, setImageFor] = useState<Goal | null>(null);
  const fileInput = useRef<HTMLInputElement>(null);

  const upload = useMutation({
    mutationFn: async ({ goal, file }: { goal: Goal; file: File }) => {
      if (!file.type.startsWith('image/')) throw new Error('Choose an image file.');
      const p = await goalsApi.imageUploadUrl(goal.id, file);
      await uploadToPresignedUrl(p, file);
      return goalsApi.attachImage(goal.id, p.key);
    },
    onSuccess: () => qc.invalidateQueries({ queryKey: ['goals'] }),
  });

  const totalSaved = goals.reduce((s, g) => s + Number(g.saved), 0);

  return (
    <div>
      <PageHeader title="Savings goals" description={goals.length ? `You have saved ${formatLKR(totalSaved, { whole: true })} across ${goals.length} goal${goals.length === 1 ? '' : 's'}.` : 'Save with a purpose - a laptop, a trip, an emergency fund.'}
                  actions={<Button icon={<Plus className="h-4 w-4" />} onClick={() => setEditing({})}>New goal</Button>} />
      <ErrorBanner error={error ?? upload.error} />
      {isLoading ? <Spinner /> : goals.length === 0 ? (
        <EmptyState icon={<Target className="h-8 w-8" />} title="No savings goals yet" description="Create a goal and DayOra tells you how much to save each month."
                    action={<Button onClick={() => setEditing({})}>Create a goal</Button>} />
      ) : (
        <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-3">
          {goals.map((g) => (
            <GoalCard key={g.id} goal={g}
                      onContribute={() => setMoving({ goal: g, kind: 'CONTRIBUTE' })}
                      onWithdraw={() => setMoving({ goal: g, kind: 'WITHDRAW' })}
                      onHistory={() => setHistory(g)}
                      onEdit={() => setEditing({ goal: g })}
                      onImage={() => { setImageFor(g); fileInput.current?.click(); }} />
          ))}
        </div>
      )}
      <input ref={fileInput} type="file" accept="image/jpeg,image/png,image/webp" className="hidden"
             onChange={(e) => { const f = e.target.files?.[0]; if (f && imageFor) upload.mutate({ goal: imageFor, file: f }); e.target.value = ''; }} />
      <GoalModal state={editing} onClose={() => setEditing(null)} />
      <MoveMoneyModal state={moving} onClose={() => setMoving(null)} />
      <HistoryModal goal={history} onClose={() => setHistory(null)} />
    </div>
  );
}

function GoalModal({ state, onClose }: { state: { goal?: Goal } | null; onClose: () => void }) {
  const qc = useQueryClient();
  const goal = state?.goal;
  const [form, setForm] = useState({ name: '', targetAmount: '', deadline: '' });
  const [key, setKey] = useState<string | null>(null);
  const k = state ? goal?.id ?? 'new' : null;
  if (k !== key) {
    setKey(k);
    setForm({ name: goal?.name ?? '', targetAmount: goal ? String(goal.targetAmount) : '', deadline: goal?.deadline ?? '' });
  }
  const [deleting, setDeleting] = useState(false);
  const done = () => { qc.invalidateQueries({ queryKey: ['goals'] }); onClose(); };
  const save = useMutation({
    mutationFn: () => {
      const req = { name: form.name.trim(), targetAmount: Number(form.targetAmount), deadline: form.deadline };
      return goal ? goalsApi.update(goal.id, req) : goalsApi.create(req);
    },
    onSuccess: done,
  });
  const remove = useMutation({ mutationFn: () => goalsApi.remove(goal!.id), onSuccess: () => { setDeleting(false); done(); } });
  const valid = form.name.trim() && Number(form.targetAmount) > 0 && form.deadline > isoDate();

  return (
    <>
      <Modal open={Boolean(state)} onClose={onClose} title={goal ? 'Edit goal' : 'New savings goal'}
             footer={<>
               {goal && <Button variant="ghost" className="mr-auto text-danger" onClick={() => setDeleting(true)}>Delete</Button>}
               <Button variant="secondary" onClick={onClose}>Cancel</Button>
               <Button onClick={() => save.mutate()} disabled={!valid} loading={save.isPending}>Save</Button>
             </>}>
        <div className="flex flex-col gap-4">
          <ErrorBanner error={save.error} />
          <Input label="Goal name" value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} placeholder="e.g. Laptop fund" />
          <Input label="Target amount (Rs.)" type="number" min="1" value={form.targetAmount} onChange={(e) => setForm({ ...form, targetAmount: e.target.value })} />
          <Input label="Deadline" type="date" min={isoDate(new Date(Date.now() + 86_400_000))} value={form.deadline}
                 onChange={(e) => setForm({ ...form, deadline: e.target.value })} />
        </div>
      </Modal>
      <ConfirmDialog open={deleting} title="Delete goal?" message="The goal and its history will be removed." loading={remove.isPending}
                     onCancel={() => setDeleting(false)} onConfirm={() => remove.mutate()} />
    </>
  );
}

function MoveMoneyModal({ state, onClose }: { state: { goal: Goal; kind: 'CONTRIBUTE' | 'WITHDRAW' } | null; onClose: () => void }) {
  const qc = useQueryClient();
  const [amount, setAmount] = useState('');
  const [note, setNote] = useState('');
  const save = useMutation({
    mutationFn: () => goalsApi.contribute(state!.goal.id, { kind: state!.kind, amount: Number(amount), note: note || undefined }),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['goals'] }); setAmount(''); setNote(''); onClose(); },
  });
  const withdraw = state?.kind === 'WITHDRAW';
  const tooMuch = withdraw && Number(amount) > Number(state?.goal.saved ?? 0);
  return (
    <Modal open={Boolean(state)} onClose={onClose} size="sm" title={withdraw ? `Withdraw from ${state?.goal.name}` : `Add to ${state?.goal.name}`}
           description={state ? `Saved so far: ${formatLKR(state.goal.saved)}` : undefined}
           footer={<><Button variant="secondary" onClick={onClose}>Cancel</Button>
             <Button onClick={() => save.mutate()} disabled={!(Number(amount) > 0) || tooMuch} loading={save.isPending}>{withdraw ? 'Withdraw' : 'Add'}</Button></>}>
      <div className="flex flex-col gap-4">
        <ErrorBanner error={save.error} />
        <Input label="Amount (Rs.)" type="number" min="0" value={amount} onChange={(e) => setAmount(e.target.value)}
               error={tooMuch ? `You can withdraw at most ${formatLKR(state!.goal.saved)}` : undefined} />
        <Input label="Note (optional)" value={note} onChange={(e) => setNote(e.target.value)} maxLength={200} />
      </div>
    </Modal>
  );
}

function HistoryModal({ goal, onClose }: { goal: Goal | null; onClose: () => void }) {
  const { data = [], isLoading } = useQuery({ queryKey: ['goals', goal?.id, 'history'], queryFn: () => goalsApi.history(goal!.id), enabled: Boolean(goal) });
  return (
    <Modal open={Boolean(goal)} onClose={onClose} title={`${goal?.name ?? ''} history`}>
      {isLoading ? <Spinner /> : data.length === 0 ? <p className="text-sm text-muted">No contributions yet.</p> : (
        <ul className="divide-y divide-border">
          {data.map((c) => (
            <li key={c.id} className="flex justify-between py-2 text-sm">
              <span>{formatDate(c.date)}{c.note && <span className="text-muted"> - {c.note}</span>}</span>
              <span className={c.amount < 0 ? 'text-danger' : 'text-success'}>{c.amount < 0 ? '-' : '+'}{formatLKR(Math.abs(c.amount))}</span>
            </li>
          ))}
        </ul>
      )}
    </Modal>
  );
}
