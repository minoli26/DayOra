import { useState } from 'react';
import { useMutation } from '@tanstack/react-query';
import { Button, ErrorBanner, Input, Modal, Segmented, Select, Toggle } from '@/components/ui';
import { ApiError } from '@/lib/api';
import { isoDate } from '@/lib/format';
import { invalidateFinance, queryClient } from '@/lib/queryClient';
import { useCategories, useWallets } from '@/features/transactions/hooks';
import { CategorySelect } from '@/features/transactions/components/CategorySelect';
import { INCOME_LABELS } from '@/features/transactions/utils';
import type { IncomeType } from '@/features/transactions/api';
import { recurringApi, type Direction, type Frequency, type RecurringItem, type RecurringRequest } from '../api';

function fromItem(item?: RecurringItem | null, direction: Direction = 'EXPENSE'): RecurringRequest {
  return {
    name: item?.name ?? '',
    direction: item?.direction ?? direction,
    amount: item?.amount ?? 0,
    amountType: item?.amountType ?? 'FIXED',
    categoryId: item?.categoryId ?? null,
    incomeType: item?.incomeType ?? (direction === 'INCOME' ? 'SALARY' : null),
    walletId: item?.walletId ?? null,
    frequency: item?.frequency ?? 'MONTHLY',
    dueDay: item?.dueDay ?? new Date().getDate(),
    dueMonth: item?.dueMonth ?? null,
    startDate: item?.startDate ?? isoDate(),
    endDate: item?.endDate ?? null,
    reminderOffsets: item ? item.reminderOffsets.join(',') : '3,1',
    active: item?.active ?? true,
  };
}

/** Create or edit a recurring payment (E04-01) or recurring income (E04-05). */
export function RecurringForm({ open, item, direction, onClose }: {
  open: boolean;
  item?: RecurringItem | null;
  direction?: Direction;
  onClose: () => void;
}) {
  const { data: tree = [] } = useCategories();
  const { data: wallets } = useWallets();
  const [form, setForm] = useState<RecurringRequest>(() => fromItem(item, direction));
  const [key, setKey] = useState<string | null>(null);
  const currentKey = open ? (item?.id ?? `new-${direction}`) : null;
  if (currentKey !== key) {
    setKey(currentKey);
    if (open) setForm(fromItem(item, direction));
  }
  const [errors, setErrors] = useState<Record<string, string>>({});
  const set = <K extends keyof RecurringRequest>(k: K, v: RecurringRequest[K]) => setForm((f) => ({ ...f, [k]: v }));

  const save = useMutation({
    mutationFn: (req: RecurringRequest) => (item ? recurringApi.update(item.id, req) : recurringApi.create(req)),
    onSuccess: async () => {
      await Promise.all([invalidateFinance(), queryClient.invalidateQueries({ queryKey: ['recurring'] })]);
      onClose();
    },
    onError: (err) => err instanceof ApiError && err.fieldErrors.length && setErrors(err.fieldMap()),
  });

  function submit() {
    const e: Record<string, string> = {};
    if (!form.name.trim()) e.name = 'Give it a name, e.g. Boarding fee';
    if (!(form.amount > 0)) e.amount = 'Enter an amount greater than 0';
    if (form.direction === 'EXPENSE' && !form.categoryId) e.categoryId = 'Choose a category';
    if (form.frequency === 'WEEKLY' && (form.dueDay < 1 || form.dueDay > 7)) e.dueDay = 'Choose a day of the week';
    if (form.endDate && form.endDate < form.startDate) e.endDate = 'End date must be after the start date';
    setErrors(e);
    if (Object.keys(e).length === 0) save.mutate(form);
  }

  const isIncome = form.direction === 'INCOME';

  return (
    <Modal open={open} onClose={onClose} size="lg"
           title={item ? `Edit ${item.name}` : isIncome ? 'New recurring income' : 'New recurring payment'}
           description={isIncome ? 'Salary, allowance or any money you receive regularly.' : 'Boarding fee, electricity, water, subscriptions, instalments...'}
           footer={<><Button variant="secondary" onClick={onClose}>Cancel</Button>
             <Button onClick={submit} loading={save.isPending}>Save</Button></>}>
      <div className="grid gap-4 sm:grid-cols-2">
        {save.error && !(save.error instanceof ApiError && save.error.fieldErrors.length) && (
          <div className="sm:col-span-2"><ErrorBanner error={save.error} /></div>
        )}
        {!item && (
          <div className="sm:col-span-2">
            <Segmented<Direction> label="Type" value={form.direction} onChange={(d) => set('direction', d)}
                                  options={[{ value: 'EXPENSE', label: 'Payment' }, { value: 'INCOME', label: 'Income' }]} />
          </div>
        )}
        <Input label="Name" value={form.name} onChange={(e) => set('name', e.target.value)} error={errors.name}
               placeholder={isIncome ? 'e.g. Monthly allowance' : 'e.g. Boarding fee'} />
        <Input label="Amount (Rs.)" type="number" min="0" value={form.amount || ''} error={errors.amount}
               onChange={(e) => set('amount', Number(e.target.value))} />
        {isIncome ? (
          <Select label="Income type" value={form.incomeType ?? 'SALARY'} onChange={(e) => set('incomeType', e.target.value as IncomeType)}>
            {Object.entries(INCOME_LABELS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
          </Select>
        ) : (
          <CategorySelect tree={tree} value={form.categoryId ?? ''} onChange={(id) => set('categoryId', id || null)} error={errors.categoryId} />
        )}
        <Select label="Amount is" value={form.amountType} onChange={(e) => set('amountType', e.target.value as RecurringRequest['amountType'])}>
          <option value="FIXED">Fixed (same every time)</option>
          <option value="ESTIMATED">Estimated (e.g. electricity)</option>
        </Select>
        <Select label="Repeats" value={form.frequency}
                onChange={(e) => {
                  const f = e.target.value as Frequency;
                  setForm({ ...form, frequency: f, dueDay: f === 'WEEKLY' ? 1 : form.dueDay, dueMonth: f === 'YEARLY' ? form.dueMonth ?? 1 : null });
                }}>
          <option value="WEEKLY">Weekly</option>
          <option value="MONTHLY">Monthly</option>
          <option value="YEARLY">Yearly</option>
        </Select>
        {form.frequency === 'WEEKLY' ? (
          <Select label="Day of week" value={form.dueDay} onChange={(e) => set('dueDay', Number(e.target.value))} error={errors.dueDay}>
            {['Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday', 'Sunday'].map((d, i) => <option key={d} value={i + 1}>{d}</option>)}
          </Select>
        ) : (
          <div className="grid grid-cols-2 gap-3">
            <Input label="Due day" type="number" min={1} max={31} value={form.dueDay}
                   onChange={(e) => set('dueDay', Number(e.target.value))} hint="Short months use their last day" />
            {form.frequency === 'YEARLY' && (
              <Select label="Month" value={form.dueMonth ?? 1} onChange={(e) => set('dueMonth', Number(e.target.value))}>
                {['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'].map((m, i) => <option key={m} value={i + 1}>{m}</option>)}
              </Select>
            )}
          </div>
        )}
        <Input label="Starts" type="date" value={form.startDate} onChange={(e) => set('startDate', e.target.value)} />
        <Input label="Ends (optional)" type="date" value={form.endDate ?? ''} error={errors.endDate}
               onChange={(e) => set('endDate', e.target.value || null)} hint="For instalments that finish" />
        <Select label="Wallet" value={form.walletId ?? ''} onChange={(e) => set('walletId', e.target.value || null)}>
          <option value="">Default wallet</option>
          {wallets?.wallets.filter((w) => !w.archived).map((w) => <option key={w.id} value={w.id}>{w.name}</option>)}
        </Select>
        {!isIncome && (
          <Input label="Remind me (days before)" value={form.reminderOffsets} error={errors.reminderOffsets}
                 onChange={(e) => set('reminderOffsets', e.target.value.replace(/\s/g, ''))} hint="Comma separated, e.g. 3,1" />
        )}
        {item && (
          <div className="sm:col-span-2">
            <Toggle label="Active" description="Paused items stop creating new bills" checked={form.active} onChange={(v) => set('active', v)} />
          </div>
        )}
      </div>
    </Modal>
  );
}
