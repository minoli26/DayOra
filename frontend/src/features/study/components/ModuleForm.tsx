import { useState } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { Button, ConfirmDialog, ErrorBanner, Input, Modal } from '@/components/ui';
import { cn } from '@/lib/cn';
import { MODULE_COLORS, studyApi, type StudyModule } from '../api';

/** Add / edit a module (E09-02). */
export function ModuleModal({ open, semesterId, module, onClose }: {
  open: boolean;
  semesterId: string;
  module?: StudyModule;
  onClose: () => void;
}) {
  const qc = useQueryClient();
  const blank = { code: '', name: '', credits: '3', lecturer: '', color: MODULE_COLORS[0] };
  const [form, setForm] = useState(blank);
  const [key, setKey] = useState<string | null>(null);
  const k = open ? module?.id ?? 'new' : null;
  if (k !== key) {
    setKey(k);
    setForm(module ? { code: module.code, name: module.name, credits: String(module.credits), lecturer: module.lecturer ?? '', color: module.color } : blank);
  }
  const [deleting, setDeleting] = useState(false);
  const done = () => { qc.invalidateQueries({ queryKey: ['study'] }); onClose(); };
  const save = useMutation({
    mutationFn: () => {
      const req = { semesterId: module?.semesterId ?? semesterId, code: form.code.trim(), name: form.name.trim(), credits: Number(form.credits), lecturer: form.lecturer.trim() || undefined, color: form.color };
      return module ? studyApi.updateModule(module.id, req) : studyApi.createModule(req);
    },
    onSuccess: done,
  });
  const remove = useMutation({ mutationFn: () => studyApi.removeModule(module!.id), onSuccess: () => { setDeleting(false); done(); } });
  const valid = form.code.trim() && form.name.trim() && Number(form.credits) >= 0 && form.credits !== '';

  return (
    <>
      <Modal open={open} onClose={onClose} title={module ? `Edit ${module.code}` : 'Add module'}
             footer={<>
               {module && <Button variant="ghost" className="mr-auto text-danger" onClick={() => setDeleting(true)}>Delete</Button>}
               <Button variant="secondary" onClick={onClose}>Cancel</Button>
               <Button onClick={() => save.mutate()} disabled={!valid} loading={save.isPending}>Save</Button>
             </>}>
        <div className="flex flex-col gap-4">
          <ErrorBanner error={save.error} />
          <div className="grid grid-cols-3 gap-3">
            <Input label="Code" value={form.code} maxLength={20} onChange={(e) => setForm({ ...form, code: e.target.value })} placeholder="SE2020" />
            <div className="col-span-2">
              <Input label="Module name" value={form.name} maxLength={120} onChange={(e) => setForm({ ...form, name: e.target.value })} placeholder="Software Architecture" />
            </div>
          </div>
          <div className="grid grid-cols-3 gap-3">
            <Input label="Credits" type="number" min="0" step="0.5" value={form.credits} onChange={(e) => setForm({ ...form, credits: e.target.value })} />
            <div className="col-span-2">
              <Input label="Lecturer (optional)" value={form.lecturer} maxLength={120} onChange={(e) => setForm({ ...form, lecturer: e.target.value })} />
            </div>
          </div>
          <fieldset>
            <legend className="label">Colour</legend>
            <div className="flex flex-wrap gap-2">
              {MODULE_COLORS.map((c) => (
                <button key={c} type="button" aria-label={`Colour ${c}`} aria-pressed={form.color === c} onClick={() => setForm({ ...form, color: c })}
                        className={cn('h-8 w-8 rounded-full ring-offset-2 ring-offset-surface transition', form.color === c && 'ring-2 ring-fg')}
                        style={{ backgroundColor: c }} />
              ))}
            </div>
          </fieldset>
        </div>
      </Modal>
      <ConfirmDialog open={deleting} title={`Delete ${module?.code}?`} message="Its timetable, assignments and other study data are deleted too."
                     loading={remove.isPending} onCancel={() => setDeleting(false)} onConfirm={() => remove.mutate()} />
    </>
  );
}
