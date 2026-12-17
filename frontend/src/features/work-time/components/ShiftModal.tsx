import { useState } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { Button, ConfirmDialog, ErrorBanner, Input, Modal, Toggle } from '@/components/ui';
import { cn } from '@/lib/cn';
import { isoDate } from '@/lib/format';
import { DAY_NAMES, SHIFT_COLORS, workTimeApi, type Shift } from '../api';



/** Create / edit a recurring work shift, e.g. Sat and Sun 08:00 - 14:00 (E16-02). */
export function ShiftModal({ open, shift, onClose }: { open: boolean; shift?: Shift; onClose: () => void }) {
  const qc = useQueryClient();
  const init = () => ({
    title: shift?.title ?? '', days: shift?.days ?? [6, 7], startTime: shift?.startTime.slice(0, 5) ?? '08:00', endTime: shift?.endTime.slice(0, 5) ?? '14:00',
    fromDate: shift?.fromDate ?? isoDate(), toDate: shift?.toDate ?? '', location: shift?.location ?? '', fixed: shift?.fixed ?? true, color: shift?.color ?? SHIFT_COLORS[0],
  });
  const [form, setForm] = useState(init);
  const [key, setKey] = useState<string | null>(null);
  const k = open ? shift?.id ?? 'new' : null;
  if (k !== key) { setKey(k); setForm(init()); }
  const [deleting, setDeleting] = useState(false);
  const done = () => { qc.invalidateQueries({ queryKey: ['work-time'] }); onClose(); };
  const save = useMutation({
    mutationFn: () => {
      const req = { ...form, title: form.title.trim(), toDate: form.toDate || null, location: form.location || undefined };
      return shift ? workTimeApi.updateShift(shift.id, req) : workTimeApi.createShift(req);
    },
    onSuccess: done,
  });
  const remove = useMutation({ mutationFn: () => workTimeApi.removeShift(shift!.id), onSuccess: () => { setDeleting(false); done(); } });
  const toggleDay = (d: number) => setForm({ ...form, days: form.days.includes(d) ? form.days.filter((x) => x !== d) : [...form.days, d].sort() });
  const timeBad = form.endTime <= form.startTime;
  const rangeBad = form.toDate !== '' && form.toDate < form.fromDate;
  return (
    <>
      <Modal open={open} onClose={onClose} title={shift ? 'Edit shift' : 'New shift'}
             footer={<>
               {shift && <Button variant="ghost" className="mr-auto text-danger" onClick={() => setDeleting(true)}>Delete</Button>}
               <Button variant="secondary" onClick={onClose}>Cancel</Button>
               <Button onClick={() => save.mutate()} disabled={!form.title.trim() || form.days.length === 0 || timeBad || rangeBad} loading={save.isPending}>Save</Button>
             </>}>
        <div className="flex flex-col gap-4">
          <ErrorBanner error={save.error} />
          <Input label="Title" value={form.title} maxLength={100} onChange={(e) => setForm({ ...form, title: e.target.value })} placeholder="Café shift" />
          <fieldset>
            <legend className="mb-1.5 text-sm font-medium">Repeats on</legend>
            <div className="flex flex-wrap gap-1.5">
              {DAY_NAMES.map((n, i) => (
                <button key={n} type="button" aria-pressed={form.days.includes(i + 1)} onClick={() => toggleDay(i + 1)}
                        className={cn('rounded-lg border px-3 py-1.5 text-sm', form.days.includes(i + 1) ? 'border-brand bg-brand text-brand-fg' : 'border-border')}>{n}</button>
              ))}
            </div>
          </fieldset>
          <div className="grid grid-cols-2 gap-3">
            <Input label="Start time" type="time" value={form.startTime} onChange={(e) => setForm({ ...form, startTime: e.target.value })} />
            <Input label="End time" type="time" value={form.endTime} onChange={(e) => setForm({ ...form, endTime: e.target.value })} error={timeBad ? 'After the start' : undefined} />
            <Input label="From" type="date" value={form.fromDate} onChange={(e) => setForm({ ...form, fromDate: e.target.value })} />
            <Input label="Until (optional)" type="date" value={form.toDate} onChange={(e) => setForm({ ...form, toDate: e.target.value })} error={rangeBad ? 'After the start date' : undefined} />
          </div>
          <Input label="Location" value={form.location} maxLength={150} onChange={(e) => setForm({ ...form, location: e.target.value })} />
          <Toggle checked={form.fixed} onChange={(v) => setForm({ ...form, fixed: v })} label="Fixed shift" description="Study planning will not schedule over fixed shifts" />
          <div className="flex gap-2">
            {SHIFT_COLORS.map((c) => (
              <button key={c} type="button" aria-label={`Colour ${c}`} aria-pressed={form.color === c} onClick={() => setForm({ ...form, color: c })}
                      className={cn('h-7 w-7 rounded-full ring-offset-2', form.color === c && 'ring-2 ring-brand')} style={{ background: c }} />
            ))}
          </div>
        </div>
      </Modal>
      <ConfirmDialog open={deleting} title="Delete shift?" message="It is removed from every week." loading={remove.isPending}
                     onCancel={() => setDeleting(false)} onConfirm={() => remove.mutate()} />
    </>
  );
}
