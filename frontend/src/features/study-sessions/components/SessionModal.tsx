import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Button, ConfirmDialog, ErrorBanner, Input, Modal, Select } from '@/components/ui';
import { isoToLocalInput, localInputToIso } from '@/lib/format';
import { studyApi, studyKeys } from '@/features/study/api';
import { assessmentApi, assessmentKeys } from '@/features/assessments/api';
import { studySessionApi, type StudySession } from '../api';

/** Plan a study session for a module or one of its assignments (E11-01). */
export function SessionModal({ open, session, onClose }: { open: boolean; session?: StudySession; onClose: () => void }) {
  const qc = useQueryClient();
  const modules = useQuery({ queryKey: studyKeys.modules(), queryFn: () => studyApi.modules(), enabled: open });
  const init = () => {
    const d = new Date();
    d.setDate(d.getDate() + 1);
    d.setHours(19, 0, 0, 0);
    return {
      moduleId: session?.module?.id ?? '', assignmentId: session?.assignmentId ?? '', title: session?.title ?? '',
      plannedStart: isoToLocalInput(session?.plannedStart ?? d.toISOString()), plannedMinutes: String(session?.plannedMinutes ?? 90),
    };
  };
  const [form, setForm] = useState(init);
  const [key, setKey] = useState<string | null>(null);
  const k = open ? session?.id ?? 'new' : null;
  if (k !== key) { setKey(k); setForm(init()); }
  const moduleChoice = form.moduleId || modules.data?.[0]?.id || '';
  const assignments = useQuery({ queryKey: assessmentKeys.assignments(moduleChoice), queryFn: () => assessmentApi.assignments({ moduleId: moduleChoice }), enabled: open && Boolean(moduleChoice) });
  const openAssignments = (assignments.data ?? []).filter((a) => a.status === 'NOT_STARTED' || a.status === 'IN_PROGRESS');
  const [deleting, setDeleting] = useState(false);
  const done = () => { qc.invalidateQueries({ queryKey: ['study-sessions'] }); onClose(); };
  const save = useMutation({
    mutationFn: () => {
      const req = { moduleId: moduleChoice, assignmentId: form.assignmentId || undefined, title: form.title || undefined, plannedStart: localInputToIso(form.plannedStart), plannedMinutes: Number(form.plannedMinutes) };
      return session ? studySessionApi.update(session.id, req) : studySessionApi.plan(req);
    },
    onSuccess: done,
  });
  const remove = useMutation({ mutationFn: () => studySessionApi.removeSession(session!.id), onSuccess: () => { setDeleting(false); done(); } });
  const minutes = Number(form.plannedMinutes);
  return (
    <>
      <Modal open={open} onClose={onClose} title={session ? 'Edit study session' : 'Plan a study session'}
             description="Sessions cannot overlap your fixed lecture times."
             footer={<>
               {session && <Button variant="ghost" className="mr-auto text-danger" onClick={() => setDeleting(true)}>Delete</Button>}
               <Button variant="secondary" onClick={onClose}>Cancel</Button>
               <Button onClick={() => save.mutate()} disabled={!moduleChoice || !(minutes >= 5 && minutes <= 720) || !form.plannedStart} loading={save.isPending}>Save</Button>
             </>}>
        <div className="flex flex-col gap-4">
          <ErrorBanner error={save.error} />
          <Select label="Module" value={moduleChoice} onChange={(e) => setForm({ ...form, moduleId: e.target.value, assignmentId: '' })}>
            {(modules.data ?? []).map((m) => <option key={m.id} value={m.id}>{m.code} - {m.name}</option>)}
          </Select>
          <Select label="For assignment (optional)" value={form.assignmentId} onChange={(e) => setForm({ ...form, assignmentId: e.target.value })}>
            <option value="">General revision</option>
            {openAssignments.map((a) => <option key={a.id} value={a.id}>{a.title}</option>)}
          </Select>
          <Input label="Title (optional)" value={form.title} maxLength={150} onChange={(e) => setForm({ ...form, title: e.target.value })} placeholder="e.g. Revise sorting algorithms" />
          <div className="grid grid-cols-2 gap-3">
            <Input label="Starts" type="datetime-local" value={form.plannedStart} onChange={(e) => setForm({ ...form, plannedStart: e.target.value })} />
            <Input label="Minutes" type="number" min="5" max="720" step="5" value={form.plannedMinutes} onChange={(e) => setForm({ ...form, plannedMinutes: e.target.value })} />
          </div>
        </div>
      </Modal>
      <ConfirmDialog open={deleting} title="Delete this session?" message="Logged time stays in your history." loading={remove.isPending}
                     onCancel={() => setDeleting(false)} onConfirm={() => remove.mutate()} />
    </>
  );
}
