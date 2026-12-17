import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Button, ConfirmDialog, ErrorBanner, Input, Modal, Select, Textarea } from '@/components/ui';
import { isoToLocalInput, localInputToIso } from '@/lib/format';
import { studyApi, studyKeys } from '@/features/study/api';
import { assessmentApi, type Assignment } from '../api';

/** Create / edit an assignment (E10-01). */
export function AssignmentModal({ open, assignment, moduleId, onClose }: { open: boolean; assignment?: Assignment; moduleId?: string; onClose: () => void }) {
  const qc = useQueryClient();
  const modules = useQuery({ queryKey: studyKeys.modules(), queryFn: () => studyApi.modules(), enabled: open });
  const init = () => ({
    moduleId: assignment?.module?.id ?? moduleId ?? '',
    title: assignment?.title ?? '',
    description: assignment?.description ?? '',
    dueAt: assignment ? isoToLocalInput(assignment.dueAt) : '',
    weight: assignment ? String(assignment.weight) : '',
    effortHours: assignment?.effortHours != null ? String(assignment.effortHours) : '',
    difficulty: String(assignment?.difficulty ?? 3),
  });
  const [form, setForm] = useState(init);
  const [key, setKey] = useState<string | null>(null);
  const k = open ? assignment?.id ?? 'new' : null;
  if (k !== key) { setKey(k); setForm(init()); }
  const moduleChoice = form.moduleId || modules.data?.[0]?.id || '';
  const [deleting, setDeleting] = useState(false);
  const done = () => { qc.invalidateQueries({ queryKey: ['assessments'] }); qc.invalidateQueries({ queryKey: ['study'] }); onClose(); };
  const save = useMutation({
    mutationFn: () => {
      const req = {
        moduleId: moduleChoice, title: form.title.trim(), description: form.description || undefined, dueAt: localInputToIso(form.dueAt),
        weight: form.weight ? Number(form.weight) : 0, effortHours: form.effortHours ? Number(form.effortHours) : undefined, difficulty: Number(form.difficulty),
      };
      return assignment ? assessmentApi.updateAssignment(assignment.id, req) : assessmentApi.createAssignment(req);
    },
    onSuccess: done,
  });
  const remove = useMutation({ mutationFn: () => assessmentApi.removeAssignment(assignment!.id), onSuccess: () => { setDeleting(false); done(); } });
  const weightBad = form.weight !== '' && (Number(form.weight) < 0 || Number(form.weight) > 100);

  return (
    <>
      <Modal open={open} onClose={onClose} title={assignment ? 'Edit assignment' : 'New assignment'}
             footer={<>
               {assignment && <Button variant="ghost" className="mr-auto text-danger" onClick={() => setDeleting(true)}>Delete</Button>}
               <Button variant="secondary" onClick={onClose}>Cancel</Button>
               <Button onClick={() => save.mutate()} disabled={!moduleChoice || !form.title.trim() || !form.dueAt || weightBad} loading={save.isPending}>Save</Button>
             </>}>
        <div className="flex flex-col gap-4">
          <ErrorBanner error={save.error} />
          {!moduleId && (
            <Select label="Module" value={moduleChoice} onChange={(e) => setForm({ ...form, moduleId: e.target.value })}>
              {(modules.data ?? []).map((m) => <option key={m.id} value={m.id}>{m.code} - {m.name}</option>)}
            </Select>
          )}
          <Input label="Title" value={form.title} maxLength={150} onChange={(e) => setForm({ ...form, title: e.target.value })} placeholder="Coursework 1 - design report" />
          <Input label="Due" type="datetime-local" value={form.dueAt} onChange={(e) => setForm({ ...form, dueAt: e.target.value })} />
          <div className="grid grid-cols-3 gap-3">
            <Input label="Weight (%)" type="number" min="0" max="100" value={form.weight} onChange={(e) => setForm({ ...form, weight: e.target.value })} error={weightBad ? '0 - 100' : undefined} />
            <Input label="Effort (hours)" type="number" min="0" step="0.5" value={form.effortHours} onChange={(e) => setForm({ ...form, effortHours: e.target.value })} />
            <Select label="Difficulty" value={form.difficulty} onChange={(e) => setForm({ ...form, difficulty: e.target.value })}>
              {[1, 2, 3, 4, 5].map((d) => <option key={d} value={d}>{d} - {['Very easy', 'Easy', 'Medium', 'Hard', 'Very hard'][d - 1]}</option>)}
            </Select>
          </div>
          <Textarea label="Notes (optional)" rows={3} value={form.description} onChange={(e) => setForm({ ...form, description: e.target.value })} />
        </div>
      </Modal>
      <ConfirmDialog open={deleting} title="Delete assignment?" message="Its checklist and status history are deleted too." loading={remove.isPending}
                     onCancel={() => setDeleting(false)} onConfirm={() => remove.mutate()} />
    </>
  );
}

/** Record marks and feedback; the assignment becomes Graded (E10-02). */
export function GradeModal({ assignment, onClose }: { assignment: Assignment | null; onClose: () => void }) {
  const qc = useQueryClient();
  const [form, setForm] = useState({ marks: '', maxMarks: '100', feedback: '' });
  const [key, setKey] = useState<string | null>(null);
  if ((assignment?.id ?? null) !== key) {
    setKey(assignment?.id ?? null);
    setForm({ marks: assignment?.marks != null ? String(assignment.marks) : '', maxMarks: String(assignment?.maxMarks ?? 100), feedback: assignment?.feedback ?? '' });
  }
  const save = useMutation({
    mutationFn: () => assessmentApi.grade(assignment!.id, { marks: Number(form.marks), maxMarks: Number(form.maxMarks), feedback: form.feedback || undefined }),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['assessments'] }); onClose(); },
  });
  const tooHigh = Number(form.marks) > Number(form.maxMarks);
  return (
    <Modal open={Boolean(assignment)} onClose={onClose} size="sm" title={`Grade: ${assignment?.title ?? ''}`}
           footer={<><Button variant="secondary" onClick={onClose}>Cancel</Button>
             <Button onClick={() => save.mutate()} disabled={form.marks === '' || tooHigh || !(Number(form.maxMarks) > 0)} loading={save.isPending}>Save grade</Button></>}>
      <div className="flex flex-col gap-4">
        <ErrorBanner error={save.error} />
        <div className="grid grid-cols-2 gap-3">
          <Input label="Marks" type="number" min="0" value={form.marks} onChange={(e) => setForm({ ...form, marks: e.target.value })} error={tooHigh ? 'More than the maximum' : undefined} />
          <Input label="Out of" type="number" min="1" value={form.maxMarks} onChange={(e) => setForm({ ...form, maxMarks: e.target.value })} />
        </div>
        <Textarea label="Feedback (optional)" rows={3} value={form.feedback} onChange={(e) => setForm({ ...form, feedback: e.target.value })} />
      </div>
    </Modal>
  );
}
