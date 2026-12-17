import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Button, ConfirmDialog, ErrorBanner, Input, Modal, Select, Textarea, Toggle } from '@/components/ui';
import { isoToLocalInput, localInputToIso } from '@/lib/format';
import { PRIORITY_LABEL, STATUSES, STATUS_LABEL, workApi, type Priority, type Task, type TaskStatus } from '../api';

type UrgentChoice = 'auto' | 'yes' | 'no';

/** Create / edit a work task (E15-01, E15-02, E15-05). */
export function TaskModal({ open, task, projectId, status, onClose }: { open: boolean; task?: Task; projectId?: string; status?: TaskStatus; onClose: () => void }) {
  const qc = useQueryClient();
  const projects = useQuery({ queryKey: ['work', 'projects', false], queryFn: () => workApi.projects(false), enabled: open });
  const init = () => ({
    title: task?.title ?? '',
    description: task?.description ?? '',
    projectId: task?.project?.id ?? projectId ?? '',
    priority: (task?.priority ?? 'MEDIUM') as Priority,
    status: (task?.status ?? status ?? 'TODO') as TaskStatus,
    dueAt: task?.dueAt ? isoToLocalInput(task.dueAt) : '',
    estimate: task?.estimateMinutes != null ? String(task.estimateMinutes) : '',
    tags: (task?.tags ?? []).join(', '),
    important: task?.important ?? false,
    urgent: (task?.urgent == null ? 'auto' : task.urgent ? 'yes' : 'no') as UrgentChoice,
  });
  const [form, setForm] = useState(init);
  const [key, setKey] = useState<string | null>(null);
  const k = open ? task?.id ?? 'new' : null;
  if (k !== key) { setKey(k); setForm(init()); }
  const [deleting, setDeleting] = useState(false);
  const done = () => { qc.invalidateQueries({ queryKey: ['work'] }); onClose(); };
  const save = useMutation({
    mutationFn: () => {
      const req = {
        title: form.title.trim(), description: form.description || undefined, projectId: form.projectId || null, priority: form.priority, status: form.status,
        dueAt: form.dueAt ? localInputToIso(form.dueAt) : null, estimateMinutes: form.estimate ? Number(form.estimate) : null,
        tags: form.tags.split(',').map((t) => t.trim()).filter(Boolean), important: form.important, urgent: form.urgent === 'auto' ? null : form.urgent === 'yes',
      };
      return task ? workApi.updateTask(task.id, req) : workApi.createTask(req);
    },
    onSuccess: done,
  });
  const remove = useMutation({ mutationFn: () => workApi.removeTask(task!.id), onSuccess: () => { setDeleting(false); done(); } });
  const estimateBad = form.estimate !== '' && !(Number(form.estimate) > 0);

  return (
    <>
      <Modal open={open} onClose={onClose} title={task ? 'Edit task' : 'New task'}
             footer={<>
               {task && <Button variant="ghost" className="mr-auto text-danger" onClick={() => setDeleting(true)}>Delete</Button>}
               <Button variant="secondary" onClick={onClose}>Cancel</Button>
               <Button onClick={() => save.mutate()} disabled={!form.title.trim() || estimateBad} loading={save.isPending}>Save</Button>
             </>}>
        <div className="flex flex-col gap-4">
          <ErrorBanner error={save.error} />
          <Input label="Title" value={form.title} maxLength={150} onChange={(e) => setForm({ ...form, title: e.target.value })} placeholder="Prepare client demo" />
          <div className="grid grid-cols-2 gap-3">
            <Select label="Project" value={form.projectId} onChange={(e) => setForm({ ...form, projectId: e.target.value })}>
              <option value="">No project</option>
              {(projects.data ?? []).map((p) => <option key={p.id} value={p.id}>{p.name}</option>)}
            </Select>
            <Select label="Priority" value={form.priority} onChange={(e) => setForm({ ...form, priority: e.target.value as Priority })}>
              {(Object.keys(PRIORITY_LABEL) as Priority[]).map((p) => <option key={p} value={p}>{PRIORITY_LABEL[p]}</option>)}
            </Select>
            <Select label="Status" value={form.status} onChange={(e) => setForm({ ...form, status: e.target.value as TaskStatus })}>
              {STATUSES.map((s) => <option key={s} value={s}>{STATUS_LABEL[s]}</option>)}
            </Select>
            <Input label="Estimate (minutes)" type="number" min="1" value={form.estimate} onChange={(e) => setForm({ ...form, estimate: e.target.value })} error={estimateBad ? 'More than 0' : undefined} />
          </div>
          <Input label="Due (optional)" type="datetime-local" value={form.dueAt} onChange={(e) => setForm({ ...form, dueAt: e.target.value })} />
          <Input label="Tags" value={form.tags} onChange={(e) => setForm({ ...form, tags: e.target.value })} placeholder="client, frontend" />
          <div className="grid grid-cols-2 items-end gap-3">
            <Toggle checked={form.important} onChange={(v) => setForm({ ...form, important: v })} label="Important" description="Matters for your goals" />
            <Select label="Urgent" value={form.urgent} onChange={(e) => setForm({ ...form, urgent: e.target.value as UrgentChoice })}>
              <option value="auto">Automatic (due within 2 days)</option>
              <option value="yes">Yes</option>
              <option value="no">No</option>
            </Select>
          </div>
          <Textarea label="Description (optional)" rows={3} value={form.description} onChange={(e) => setForm({ ...form, description: e.target.value })} />
        </div>
      </Modal>
      <ConfirmDialog open={deleting} title="Delete task?" message="Its subtasks are deleted too." loading={remove.isPending}
                     onCancel={() => setDeleting(false)} onConfirm={() => remove.mutate()} />
    </>
  );
}
