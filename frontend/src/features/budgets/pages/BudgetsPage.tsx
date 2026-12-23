import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Lightbulb, PiggyBank, Plus } from 'lucide-react';
import { Button, Card, CardHeader, CategoryIcon, ConfirmDialog, EmptyState, ErrorBanner, Input, Modal, PageHeader, Segmented, Spinner, Toggle } from '@/components/ui';
import { formatLKR } from '@/lib/format';
import { useCategories } from '@/features/transactions/hooks';
import { CategorySelect } from '@/features/transactions/components/CategorySelect';
import { budgetApi, type Budget, type BudgetRequest, type BudgetSuggestion, type Period } from '../api';
import { BudgetCard } from '../components/BudgetCard';

type Draft = { budget?: Budget; initial: BudgetRequest };

/** E03-01 .. E03-05 */
export function BudgetsPage() {
  const qc = useQueryClient();
  const { data: budgets = [], isLoading, error } = useQuery({ queryKey: ['budgets'], queryFn: budgetApi.list });
  const { data: suggestions = [] } = useQuery({ queryKey: ['budgets', 'suggestions'], queryFn: budgetApi.suggestions });
  const [draft, setDraft] = useState<Draft | null>(null);
  const [deleting, setDeleting] = useState<Budget | null>(null);
  const remove = useMutation({
    mutationFn: (id: string) => budgetApi.remove(id),
    onSuccess: () => { setDeleting(null); qc.invalidateQueries({ queryKey: ['budgets'] }); },
  });

  const newDraft = (s?: BudgetSuggestion): Draft => ({
    initial: { categoryId: s?.categoryId ?? null, period: 'MONTHLY', amount: s?.suggestedMonthly ?? 0, rollover: false },
  });

  return (
    <div>
      <PageHeader title="Budgets" description="Weekly or monthly limits. You get alerts at 50%, 80% and 100%."
                  actions={<Button icon={<Plus className="h-4 w-4" />} onClick={() => setDraft(newDraft())}>New budget</Button>} />
      <ErrorBanner error={error} />
      {isLoading ? <Spinner /> : budgets.length === 0 ? (
        <EmptyState icon={<PiggyBank className="h-8 w-8" />} title="No budgets yet"
                    description="Start with a food budget - it is where most small spending goes."
                    action={<Button onClick={() => setDraft(newDraft())}>Create a budget</Button>} />
      ) : (
        <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-3">
          {budgets.map((b) => (
            <BudgetCard key={b.id} budget={b}
                        onEdit={() => setDraft({ budget: b, initial: { categoryId: b.categoryId, period: b.period, amount: b.amount, rollover: b.rollover } })}
                        onDelete={() => setDeleting(b)} />
          ))}
        </div>
      )}

      {suggestions.length > 0 && (
        <Card className="mt-6">
          <CardHeader title="Suggested realistic budgets" subtitle="Limits you can actually keep, from what you spent in the last 3 months. Press Use this to start one."
                      icon={<Lightbulb className="h-5 w-5" />} />
          <div className="divide-y divide-border">
            {suggestions.slice(0, 6).map((s) => (
              <div key={s.categoryId ?? 'overall'} className="flex flex-col gap-2 py-3 sm:flex-row sm:items-center">
                <div className="flex flex-1 items-start gap-3">
                  <CategoryIcon name={s.categoryIcon} color={s.categoryColor} />
                  <div className="min-w-0">
                    <p className="font-medium">{s.categoryName}: {formatLKR(s.suggestedMonthly, { whole: true })} / month</p>
                    <p className="text-xs text-muted">
                      You usually spend about {formatLKR(s.average, { whole: true })} a month
                      {Math.abs(s.trendPerMonth) >= 50 && (
                        <span className={s.trendPerMonth > 0 ? 'text-warning' : 'text-success'}>
                          {' '}· {s.trendPerMonth > 0 ? 'going up' : 'going down'} by {formatLKR(Math.abs(s.trendPerMonth), { whole: true })} a month
                        </span>
                      )}
                    </p>
                    <details className="mt-1 text-xs text-muted">
                      <summary className="cursor-pointer select-none hover:text-fg">How we got this</summary>
                      <p className="mt-1">{s.explanation}</p>
                    </details>
                  </div>
                </div>
                <Button variant="secondary" size="sm" onClick={() => setDraft(newDraft(s))}>Use this</Button>
              </div>
            ))}
          </div>
        </Card>
      )}

      <BudgetModal draft={draft} onClose={() => setDraft(null)} />
      <ConfirmDialog open={Boolean(deleting)} title="Delete budget?" message={`Delete the ${deleting?.categoryName} budget?`}
                     loading={remove.isPending} onCancel={() => setDeleting(null)} onConfirm={() => deleting && remove.mutate(deleting.id)} />
    </div>
  );
}

function BudgetModal({ draft, onClose }: { draft: Draft | null; onClose: () => void }) {
  const qc = useQueryClient();
  const { data: tree = [] } = useCategories();
  const [form, setForm] = useState<BudgetRequest | null>(null);
  const [lastDraft, setLastDraft] = useState<Draft | null>(null);
  if (draft !== lastDraft) {
    setLastDraft(draft);
    setForm(draft?.initial ?? null);
  }
  const editing = draft?.budget;
  const save = useMutation({
    mutationFn: (req: BudgetRequest) =>
      editing ? budgetApi.update(editing.id, { amount: req.amount, rollover: req.rollover }) : budgetApi.create(req),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['budgets'] }); onClose(); },
  });
  if (!form) return null;
  const valid = form.amount > 0;

  return (
    <Modal open={Boolean(draft)} onClose={onClose} title={editing ? `Edit ${editing.categoryName} budget` : 'New budget'}
           footer={<><Button variant="secondary" onClick={onClose}>Cancel</Button>
             <Button onClick={() => save.mutate(form)} disabled={!valid} loading={save.isPending}>Save</Button></>}>
      <div className="flex flex-col gap-4">
        <ErrorBanner error={save.error} />
        {!editing && (
          <>
            <CategorySelect allowAll tree={tree} label="Category" value={form.categoryId ?? ''}
                            onChange={(id) => setForm({ ...form, categoryId: id || null })} />
            <p className="-mt-2 text-xs text-muted">Leave as "All categories" for an overall budget.</p>
            <div>
              <p className="label">Period</p>
              <Segmented<Period> label="Period" value={form.period} onChange={(p) => setForm({ ...form, period: p })}
                                 options={[{ value: 'WEEKLY', label: 'Weekly' }, { value: 'MONTHLY', label: 'Monthly' }]} />
            </div>
          </>
        )}
        <Input label="Amount (Rs.)" type="number" min="1" value={form.amount || ''}
               onChange={(e) => setForm({ ...form, amount: Number(e.target.value) })} />
        <Toggle label="Roll over unused budget" description="Money you do not spend is added to the next period."
                checked={form.rollover} onChange={(v) => setForm({ ...form, rollover: v })} />
      </div>
    </Modal>
  );
}
