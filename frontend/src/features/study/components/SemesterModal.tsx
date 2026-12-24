import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Archive, CheckCircle2, Pencil, Trash2 } from 'lucide-react';
import { Badge, Button, ConfirmDialog, ErrorBanner, Input, Modal, Toggle } from '@/components/ui';
import { formatDate } from '@/lib/format';
import { studyApi, studyKeys, type Semester } from '../api';

/** Manage semesters: create, edit dates, switch the active one, archive old ones, delete a mistaken one (E09-01). */
export function SemesterModal({ open, onClose }: { open: boolean; onClose: () => void }) {
  const qc = useQueryClient();
  const { data: list = [] } = useQuery({ queryKey: studyKeys.semesters, queryFn: studyApi.semesters, enabled: open });
  const [editing, setEditing] = useState<Semester | 'new' | null>(null);
  const refresh = () => qc.invalidateQueries({ queryKey: ['study'] });
  const activate = useMutation({ mutationFn: studyApi.activate, onSuccess: refresh });
  const archive = useMutation({ mutationFn: studyApi.archive, onSuccess: refresh });
  const [deleting, setDeleting] = useState<Semester | null>(null);
  const remove = useMutation({
    mutationFn: (id: string) => studyApi.removeSemester(id),
    // everything planned for its modules is gone too
    onSuccess: () => qc.invalidateQueries(),
    onSettled: () => setDeleting(null),
  });

  return (
    <Modal open={open} onClose={onClose} title="Semesters" description="Only one semester is active. Archived semesters keep their history for GPA."
           footer={<Button onClick={() => setEditing('new')}>New semester</Button>}>
      <ErrorBanner error={activate.error ?? archive.error ?? remove.error} />
      {editing ? (
        <SemesterForm semester={editing === 'new' ? undefined : editing} onDone={() => { setEditing(null); refresh(); }} />
      ) : list.length === 0 ? <p className="text-sm text-muted">No semesters yet.</p> : (
        <ul className="divide-y divide-border">
          {list.map((s) => (
            <li key={s.id} className="flex flex-wrap items-center gap-2 py-3">
              <div className="min-w-0 flex-1">
                <p className="font-medium">{s.name} {s.active && <Badge tone="success">Active</Badge>} {s.archived && <Badge>Archived</Badge>}</p>
                <p className="text-xs text-muted">{formatDate(s.startDate)} - {formatDate(s.endDate)} - {s.moduleCount} modules, {s.totalCredits} credits</p>
              </div>
              <Button size="sm" variant="ghost" icon={<Pencil className="h-3.5 w-3.5" />} onClick={() => setEditing(s)}>Edit</Button>
              {!s.active && <Button size="sm" variant="secondary" icon={<CheckCircle2 className="h-3.5 w-3.5" />} onClick={() => activate.mutate(s.id)}>Make active</Button>}
              {!s.archived && <Button size="sm" variant="ghost" icon={<Archive className="h-3.5 w-3.5" />} onClick={() => archive.mutate(s.id)}>Archive</Button>}
              <Button size="sm" variant="ghost" icon={<Trash2 className="h-3.5 w-3.5" />} aria-label={`Delete ${s.name}`} onClick={() => setDeleting(s)}>Delete</Button>
            </li>
          ))}
        </ul>
      )}
      <ConfirmDialog open={deleting !== null} title={`Delete ${deleting?.name ?? 'semester'}?`} confirmLabel="Delete semester" loading={remove.isPending}
                     message={deleting?.moduleCount
                       ? `This also deletes its ${deleting.moduleCount} module(s) with their lectures, assignments, exams, notes, quizzes and study history. This can't be undone. To keep them, use Archive instead.`
                       : "This semester has no modules. This can't be undone."}
                     onConfirm={() => deleting && remove.mutate(deleting.id)} onCancel={() => setDeleting(null)} />
    </Modal>
  );
}

export function SemesterForm({ semester, onDone }: { semester?: Semester; onDone: () => void }) {
  const [form, setForm] = useState({ name: semester?.name ?? '', startDate: semester?.startDate ?? '', endDate: semester?.endDate ?? '', active: semester?.active ?? true });
  const save = useMutation({
    mutationFn: () => (semester ? studyApi.updateSemester(semester.id, form) : studyApi.createSemester(form)),
    onSuccess: onDone,
  });
  const badDates = Boolean(form.startDate && form.endDate && form.endDate <= form.startDate);
  return (
    <form className="flex flex-col gap-4" onSubmit={(e) => { e.preventDefault(); save.mutate(); }}>
      <ErrorBanner error={save.error} />
      <Input label="Name" value={form.name} maxLength={80} onChange={(e) => setForm({ ...form, name: e.target.value })} placeholder="Year 2 Semester 1" />
      <div className="grid grid-cols-2 gap-3">
        <Input label="Starts" type="date" value={form.startDate} onChange={(e) => setForm({ ...form, startDate: e.target.value })} />
        <Input label="Ends" type="date" value={form.endDate} onChange={(e) => setForm({ ...form, endDate: e.target.value })}
               error={badDates ? 'The end date must be after the start date' : undefined} />
      </div>
      <Toggle checked={form.active} onChange={(active) => setForm({ ...form, active })} label="Active semester" description="Your timetable and Today page use the active semester." />
      <div className="flex justify-end gap-2">
        <Button variant="secondary" type="button" onClick={onDone}>Back</Button>
        <Button type="submit" disabled={!form.name.trim() || !form.startDate || !form.endDate || badDates} loading={save.isPending}>Save semester</Button>
      </div>
    </form>
  );
}
