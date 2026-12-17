import { useState } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { Button, ConfirmDialog, ErrorBanner, Input, Modal, Select, Toggle } from '@/components/ui';
import { DAYS, hhmm, SLOT_TYPE_LABEL, studyApi, type Slot, type SlotType, type StudyModule } from '../api';

/** Add / edit a weekly class (E09-03). */
export function SlotModal({ open, modules, moduleId, slot, onClose }: {
  open: boolean;
  modules: StudyModule[];
  moduleId?: string;
  slot?: Slot;
  onClose: () => void;
}) {
  const qc = useQueryClient();
  const initial = () => ({
    moduleId: slot?.moduleId ?? moduleId ?? modules[0]?.id ?? '',
    dayOfWeek: String(slot?.dayOfWeek ?? 1),
    startTime: slot ? hhmm(slot.startTime) : '08:30',
    endTime: slot ? hhmm(slot.endTime) : '10:30',
    type: slot?.type ?? ('LECTURE' as SlotType),
    venue: slot?.venue ?? '',
    link: slot?.link ?? '',
    fixed: slot?.fixed ?? true,
  });
  const [form, setForm] = useState(initial);
  const [key, setKey] = useState<string | null>(null);
  const k = open ? slot?.id ?? `new-${moduleId ?? ''}` : null;
  if (k !== key) { setKey(k); setForm(initial()); }
  const [deleting, setDeleting] = useState(false);
  const done = () => { qc.invalidateQueries({ queryKey: ['study'] }); onClose(); };
  const save = useMutation({
    mutationFn: () => {
      const req = { dayOfWeek: Number(form.dayOfWeek), startTime: form.startTime, endTime: form.endTime, type: form.type, venue: form.venue || undefined, link: form.link || undefined, fixed: form.fixed };
      return slot ? studyApi.updateSlot(slot.id, req) : studyApi.addSlot(form.moduleId, req);
    },
    onSuccess: done,
  });
  const remove = useMutation({ mutationFn: () => studyApi.removeSlot(slot!.id), onSuccess: () => { setDeleting(false); done(); } });
  const badTime = form.endTime <= form.startTime;

  return (
    <>
      <Modal open={open} onClose={onClose} title={slot ? 'Edit class' : 'Add class'}
             footer={<>
               {slot && <Button variant="ghost" className="mr-auto text-danger" onClick={() => setDeleting(true)}>Delete</Button>}
               <Button variant="secondary" onClick={onClose}>Cancel</Button>
               <Button onClick={() => save.mutate()} disabled={!form.moduleId || badTime} loading={save.isPending}>Save</Button>
             </>}>
        <div className="flex flex-col gap-4">
          <ErrorBanner error={save.error} />
          {!slot && !moduleId && (
            <Select label="Module" value={form.moduleId} onChange={(e) => setForm({ ...form, moduleId: e.target.value })}>
              {modules.map((m) => <option key={m.id} value={m.id}>{m.code} - {m.name}</option>)}
            </Select>
          )}
          <div className="grid grid-cols-2 gap-3">
            <Select label="Day" value={form.dayOfWeek} onChange={(e) => setForm({ ...form, dayOfWeek: e.target.value })}>
              {DAYS.map((d, i) => <option key={d} value={i + 1}>{d}</option>)}
            </Select>
            <Select label="Type" value={form.type} onChange={(e) => setForm({ ...form, type: e.target.value as SlotType })}>
              {(Object.keys(SLOT_TYPE_LABEL) as SlotType[]).map((t) => <option key={t} value={t}>{SLOT_TYPE_LABEL[t]}</option>)}
            </Select>
            <Input label="Starts" type="time" value={form.startTime} onChange={(e) => setForm({ ...form, startTime: e.target.value })} />
            <Input label="Ends" type="time" value={form.endTime} onChange={(e) => setForm({ ...form, endTime: e.target.value })}
                   error={badTime ? 'Must end after it starts' : undefined} />
          </div>
          <Input label="Venue (optional)" value={form.venue} maxLength={120} onChange={(e) => setForm({ ...form, venue: e.target.value })} placeholder="Main Hall A" />
          <Input label="Online link (optional)" type="url" value={form.link} maxLength={500} onChange={(e) => setForm({ ...form, link: e.target.value })} placeholder="https://" />
          <Toggle checked={form.fixed} onChange={(fixed) => setForm({ ...form, fixed })} label="Fixed time" description="Fixed classes are never moved when DayOra plans your study time." />
        </div>
      </Modal>
      <ConfirmDialog open={deleting} title="Delete this class?" message="It is removed from every week of the timetable." loading={remove.isPending}
                     onCancel={() => setDeleting(false)} onConfirm={() => remove.mutate()} />
    </>
  );
}
