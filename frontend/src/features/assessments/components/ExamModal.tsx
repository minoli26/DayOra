import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Button, ConfirmDialog, ErrorBanner, Input, Modal, Select, Textarea } from '@/components/ui';
import { isoToLocalInput, localInputToIso } from '@/lib/format';
import { studyApi, studyKeys } from '@/features/study/api';
import { assessmentApi, EXAM_TYPE_LABEL, type Exam, type ExamType } from '../api';

/** Record an exam with date, duration, venue, weighting and topics (E10-03). */
export function ExamModal({ open, exam, moduleId, onClose }: { open: boolean; exam?: Exam; moduleId?: string; onClose: () => void }) {
  const qc = useQueryClient();
  const modules = useQuery({ queryKey: studyKeys.modules(), queryFn: () => studyApi.modules(), enabled: open });
  const init = () => ({
    moduleId: exam?.module?.id ?? moduleId ?? '', title: exam?.title ?? '', examType: exam?.examType ?? ('FINAL' as ExamType),
    startsAt: exam ? isoToLocalInput(exam.startsAt) : '', durationMinutes: String(exam?.durationMinutes ?? 120), venue: exam?.venue ?? '',
    weight: exam ? String(exam.weight) : '', notes: exam?.notes ?? '', topics: '',
  });
  const [form, setForm] = useState(init);
  const [key, setKey] = useState<string | null>(null);
  const k = open ? exam?.id ?? 'new' : null;
  if (k !== key) { setKey(k); setForm(init()); }
  const moduleChoice = form.moduleId || modules.data?.[0]?.id || '';
  const [deleting, setDeleting] = useState(false);
  const done = () => { qc.invalidateQueries({ queryKey: ['assessments'] }); onClose(); };
  const save = useMutation({
    mutationFn: () => {
      const req = {
        moduleId: moduleChoice, title: form.title.trim(), examType: form.examType, startsAt: localInputToIso(form.startsAt),
        durationMinutes: Number(form.durationMinutes), venue: form.venue || undefined, weight: form.weight ? Number(form.weight) : 0,
        notes: form.notes || undefined, topics: form.topics.split('\n').map((t) => t.trim()).filter(Boolean),
      };
      return exam ? assessmentApi.updateExam(exam.id, req) : assessmentApi.createExam(req);
    },
    onSuccess: done,
  });
  const remove = useMutation({ mutationFn: () => assessmentApi.removeExam(exam!.id), onSuccess: () => { setDeleting(false); done(); } });
  return (
    <>
      <Modal open={open} onClose={onClose} title={exam ? 'Edit exam' : 'New exam'}
             footer={<>
               {exam && <Button variant="ghost" className="mr-auto text-danger" onClick={() => setDeleting(true)}>Delete</Button>}
               <Button variant="secondary" onClick={onClose}>Cancel</Button>
               <Button onClick={() => save.mutate()} disabled={!moduleChoice || !form.title.trim() || !form.startsAt} loading={save.isPending}>Save</Button>
             </>}>
        <div className="flex flex-col gap-4">
          <ErrorBanner error={save.error} />
          {!moduleId && (
            <Select label="Module" value={moduleChoice} onChange={(e) => setForm({ ...form, moduleId: e.target.value })}>
              {(modules.data ?? []).map((m) => <option key={m.id} value={m.id}>{m.code} - {m.name}</option>)}
            </Select>
          )}
          <div className="grid grid-cols-3 gap-3">
            <div className="col-span-2"><Input label="Title" value={form.title} maxLength={150} onChange={(e) => setForm({ ...form, title: e.target.value })} placeholder="Final exam" /></div>
            <Select label="Type" value={form.examType} onChange={(e) => setForm({ ...form, examType: e.target.value as ExamType })}>
              {(Object.keys(EXAM_TYPE_LABEL) as ExamType[]).map((t) => <option key={t} value={t}>{EXAM_TYPE_LABEL[t]}</option>)}
            </Select>
          </div>
          <div className="grid grid-cols-3 gap-3">
            <div className="col-span-2"><Input label="Starts" type="datetime-local" value={form.startsAt} onChange={(e) => setForm({ ...form, startsAt: e.target.value })} /></div>
            <Input label="Minutes" type="number" min="5" max="600" value={form.durationMinutes} onChange={(e) => setForm({ ...form, durationMinutes: e.target.value })} />
          </div>
          <div className="grid grid-cols-2 gap-3">
            <Input label="Venue" value={form.venue} maxLength={120} onChange={(e) => setForm({ ...form, venue: e.target.value })} />
            <Input label="Weight (%)" type="number" min="0" max="100" value={form.weight} onChange={(e) => setForm({ ...form, weight: e.target.value })} />
          </div>
          {!exam && <Textarea label="Topics to revise (one per line)" rows={3} value={form.topics} onChange={(e) => setForm({ ...form, topics: e.target.value })} />}
          <Textarea label="Notes (optional)" rows={2} value={form.notes} onChange={(e) => setForm({ ...form, notes: e.target.value })} />
        </div>
      </Modal>
      <ConfirmDialog open={deleting} title="Delete exam?" message="Its topics and result are deleted too." loading={remove.isPending}
                     onCancel={() => setDeleting(false)} onConfirm={() => remove.mutate()} />
    </>
  );
}
