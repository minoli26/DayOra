import { useState } from 'react';
import { CheckCircle2, Trash2, Wand2 } from 'lucide-react';
import { Button, ErrorBanner, Input, Modal, Select, Textarea } from '@/components/ui';
import { isoDate } from '@/lib/format';
import { invalidateFinance, queryClient } from '@/lib/queryClient';
import { useCategories } from '@/features/transactions/hooks';
import { CategorySelect } from '@/features/transactions/components/CategorySelect';
import { INCOME_LABELS } from '@/features/transactions/utils';
import type { IncomeType } from '@/features/transactions/api';
import { smartEntryApi } from '@/features/smart-entry/api';
import { recurringApi, type Direction } from '../api';
import { parseBill, splitEntries } from '../quickAdd';

const EXAMPLE = 'rent 25000 on 5th\nphone package 1500 on 5th\nrouter package 3000 on 5th\nsalary 80k on 25th';

interface Row {
  key: number;
  name: string;
  amount: string;
  dueDay: string;
  direction: Direction;
  categoryId: string;
  incomeType: IncomeType;
}

/**
 * Smart entry for Bills: type every monthly bill / income once (rent, phone, router, salary...), check them, add all.
 * Each becomes a monthly recurring item, so its bill appears in Upcoming automatically every month after that.
 */
export function BillsSmartEntry() {
  const [open, setOpen] = useState(false);
  const [text, setText] = useState('');
  const [rows, setRows] = useState<Row[]>([]);
  const [reading, setReading] = useState(false);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<unknown>(null);
  const [rowErrors, setRowErrors] = useState<Record<number, string>>({});
  const [added, setAdded] = useState<number | null>(null);
  const categories = useCategories();

  const close = () => {
    setOpen(false);
    setRows([]);
    setText('');
    setError(null);
    setRowErrors({});
    setAdded(null);
  };

  async function read() {
    setReading(true);
    setError(null);
    setAdded(null);
    const entries = splitEntries(text);
    const parsed = await Promise.all(entries.map(async (entry, i) => {
      const p = parseBill(entry);
      let categoryId = '';
      if (p.direction === 'EXPENSE') {
        // reuse the Smart entry classifier just to suggest a category; ignore it if it is unavailable
        try {
          categoryId = (await smartEntryApi.parse(p.name, 'TEXT')).category?.categoryId ?? '';
        } catch {
          categoryId = '';
        }
      }
      return {
        key: Date.now() + i, name: p.name, amount: p.amount != null ? String(p.amount) : '', dueDay: String(p.dueDay),
        direction: p.direction, categoryId, incomeType: p.incomeType ?? 'SALARY',
      } satisfies Row;
    }));
    setRows(parsed);
    setRowErrors({});
    setReading(false);
  }

  const set = (key: number, patch: Partial<Row>) => setRows((rs) => rs.map((r) => (r.key === key ? { ...r, ...patch } : r)));

  async function addAll() {
    const errs: Record<number, string> = {};
    for (const r of rows) {
      if (!r.name.trim()) errs[r.key] = 'Give it a name';
      else if (!(Number(r.amount) > 0)) errs[r.key] = 'Enter an amount';
      else if (!(Number(r.dueDay) >= 1 && Number(r.dueDay) <= 31)) errs[r.key] = 'Due day must be 1-31';
      else if (r.direction === 'EXPENSE' && !r.categoryId) errs[r.key] = 'Choose a category';
    }
    setRowErrors(errs);
    if (Object.keys(errs).length) return;

    setSaving(true);
    setError(null);
    let done = 0;
    try {
      for (const r of rows) {
        await recurringApi.create({
          name: r.name.trim(), direction: r.direction, amount: Number(r.amount), amountType: 'FIXED',
          categoryId: r.direction === 'EXPENSE' ? r.categoryId : null,
          incomeType: r.direction === 'INCOME' ? r.incomeType : null,
          walletId: null, frequency: 'MONTHLY', dueDay: Number(r.dueDay), dueMonth: null,
          startDate: isoDate(), endDate: null, reminderOffsets: '3,1', active: true,
        });
        done++;
      }
      setRows([]);
      setText('');
      setAdded(done);
    } catch (err) {
      setError(err);
      setRows((rs) => rs.slice(done)); // keep only the ones not saved yet
    } finally {
      setSaving(false);
      await Promise.all([invalidateFinance(), queryClient.invalidateQueries({ queryKey: ['recurring'] })]);
    }
  }

  return (
    <>
      <Button icon={<Wand2 className="h-4 w-4" />} onClick={() => setOpen(true)}>Smart entry</Button>
      <Modal open={open} onClose={close} size="lg" title="Smart entry for bills"
             description="Type each monthly bill or income once. After that DayOra adds them to Upcoming every month by itself.">
        <div className="space-y-4">
          <Textarea label="Your monthly bills and income" rows={4} value={text} placeholder={EXAMPLE}
                    hint="One per line (or separate with commas): name, amount and the day it is due."
                    onChange={(e) => setText(e.target.value)} />
          <div className="flex flex-wrap items-center gap-2">
            <Button icon={<Wand2 className="h-4 w-4" />} loading={reading} disabled={!text.trim()} onClick={read}>Read them</Button>
            <Button variant="ghost" onClick={() => setText(EXAMPLE)}>Use example</Button>
          </div>

          {added != null && (
            <div role="status" className="flex items-center gap-2 rounded-xl bg-success/10 px-4 py-3 text-sm text-success">
              <CheckCircle2 className="h-4 w-4" aria-hidden /> Added {added} monthly {added === 1 ? 'item' : 'items'}. They repeat every month automatically.
            </div>
          )}

          {rows.length > 0 && (
            <div className="space-y-3">
              <p className="text-sm font-semibold">Check them ({rows.length})</p>
              {rows.map((r) => (
                <div key={r.key} className="rounded-xl border border-border p-3">
                  <div className="grid gap-3 sm:grid-cols-[1fr_120px_90px_auto]">
                    <Input label="Name" value={r.name} maxLength={80} onChange={(e) => set(r.key, { name: e.target.value })} />
                    <Input label="Amount (Rs)" type="number" min="0.01" step="0.01" value={r.amount}
                           onChange={(e) => set(r.key, { amount: e.target.value })} />
                    <Input label="Due day" type="number" min={1} max={31} value={r.dueDay}
                           onChange={(e) => set(r.key, { dueDay: e.target.value })} />
                    <div className="flex items-end">
                      <Button variant="ghost" size="icon" aria-label={`Remove ${r.name}`}
                              onClick={() => setRows((rs) => rs.filter((x) => x.key !== r.key))}>
                        <Trash2 className="h-4 w-4" />
                      </Button>
                    </div>
                  </div>
                  <div className="mt-3 grid gap-3 sm:grid-cols-[160px_1fr]">
                    <Select label="Type" value={r.direction} onChange={(e) => set(r.key, { direction: e.target.value as Direction })}>
                      <option value="EXPENSE">Payment</option>
                      <option value="INCOME">Income</option>
                    </Select>
                    {r.direction === 'EXPENSE' ? (
                      <CategorySelect tree={categories.data ?? []} value={r.categoryId} onChange={(id) => set(r.key, { categoryId: id })} />
                    ) : (
                      <Select label="Income type" value={r.incomeType} onChange={(e) => set(r.key, { incomeType: e.target.value as IncomeType })}>
                        {Object.entries(INCOME_LABELS).map(([v, l]) => <option key={v} value={v}>{l}</option>)}
                      </Select>
                    )}
                  </div>
                  {rowErrors[r.key] && <p role="alert" className="mt-2 text-xs text-danger">{rowErrors[r.key]}</p>}
                </div>
              ))}
              <ErrorBanner error={error} />
              <div className="flex gap-2">
                <Button loading={saving} onClick={addAll}>Add {rows.length} monthly {rows.length === 1 ? 'item' : 'items'}</Button>
                <Button variant="ghost" onClick={() => setRows([])}>Clear</Button>
              </div>
            </div>
          )}
        </div>
      </Modal>
    </>
  );
}
