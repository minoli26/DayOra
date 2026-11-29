import { useState } from 'react';
import { useMutation } from '@tanstack/react-query';
import { Button, ErrorBanner, Input, Modal } from '@/components/ui';
import { formatDate, formatLKR, isoDate } from '@/lib/format';
import { invalidateFinance, queryClient } from '@/lib/queryClient';
import { recurringApi, type Bill } from '../api';

/** "Mark as paid" creates the real expense (or income for "received") in one step (E04-02). */
export function SettleModal({ bill, onClose }: { bill: Bill | null; onClose: () => void }) {
  const [amount, setAmount] = useState('');
  const [date, setDate] = useState(isoDate());
  const [current, setCurrent] = useState<string | null>(null);
  if ((bill?.id ?? null) !== current) {
    setCurrent(bill?.id ?? null);
    setAmount(bill ? String(bill.amount) : '');
    setDate(isoDate());
  }
  const done = async () => {
    await Promise.all([invalidateFinance(), queryClient.invalidateQueries({ queryKey: ['recurring'] })]);
    onClose();
  };
  const settle = useMutation({ mutationFn: () => recurringApi.settle(bill!.id, { amount: Number(amount), date }), onSuccess: done });
  const skip = useMutation({ mutationFn: () => recurringApi.skip(bill!.id), onSuccess: done });
  const income = bill?.direction === 'INCOME';

  return (
    <Modal open={Boolean(bill)} onClose={onClose} size="sm"
           title={income ? `Received ${bill?.name}?` : `Pay ${bill?.name}`}
           description={bill ? `${income ? 'Expected' : 'Due'} ${formatDate(bill.dueDate)} - ${formatLKR(bill.amount)}${bill.amountType === 'ESTIMATED' ? ' (estimated)' : ''}` : undefined}
           footer={<>
             <Button variant="ghost" onClick={() => skip.mutate()} loading={skip.isPending}>Skip this time</Button>
             <Button onClick={() => settle.mutate()} disabled={!(Number(amount) > 0)} loading={settle.isPending}>
               {income ? 'Mark received' : 'Mark paid'}
             </Button>
           </>}>
      <div className="flex flex-col gap-4">
        <ErrorBanner error={settle.error ?? skip.error} />
        <Input label={income ? 'Amount received (Rs.)' : 'Amount paid (Rs.)'} type="number" min="0" step="0.01" value={amount}
               onChange={(e) => setAmount(e.target.value)} hint={bill?.amountType === 'ESTIMATED' ? 'Enter the real amount on the bill' : undefined} />
        <Input label="Date" type="date" value={date} max={isoDate()} onChange={(e) => setDate(e.target.value)} />
        <p className="text-xs text-muted">This also records the {income ? 'income' : 'expense'} in your transactions and updates your balance.</p>
      </div>
    </Modal>
  );
}
