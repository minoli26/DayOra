import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Button, ConfirmDialog, ErrorBanner, Input, Modal, Select, Textarea } from '@/components/ui';
import { isoToLocalInput, localInputToIso } from '@/lib/format';
import { workApi } from '@/features/work/api';
import { workTimeApi, type Meeting } from '../api';

const REMINDERS = [{ v: '', l: 'No reminder' }, { v: '10', l: '10 minutes before' }, { v: '30', l: '30 minutes before' }, { v: '60', l: '1 hour before' }, { v: '1440', l: '1 day before' }];

/** Create / edit a meeting with a video link, location, notes and a reminder (E16-01). */
export function MeetingModal({ open, meeting, onClose }: { open: boolean; meeting?: Meeting; onClose: () => void }) {
  const qc = useQueryClient();
  const projects = useQuery({ queryKey: ['work', 'projects', false], queryFn: () => workApi.projects(false), enabled: open });
  const init = () => ({
    title: meeting?.title ?? '', startsAt: meeting ? isoToLocalInput(meeting.startsAt) : '', endsAt: meeting ? isoToLocalInput(meeting.endsAt) : '',
    location: meeting?.location ?? '', link: meeting?.link ?? '', notes: meeting?.notes ?? '',
    reminder: meeting?.reminderMinutes != null ? String(meeting.reminderMinutes) : '30', projectId: meeting?.project?.id ?? '',
  });
  const [form, setForm] = useState(init);
  const [key, setKey] = useState<string | null>(null);
  const k = open ? meeting?.id ?? 'new' : null;
  if (k !== key) { setKey(k); setForm(init()); }
  const [deleting, setDeleting] = useState(false);
  const done = () => { qc.invalidateQueries({ queryKey: ['work-time'] }); onClose(); };
  const save = useMutation({
    mutationFn: () => {
      const req = {
        title: form.title.trim(), startsAt: localInputToIso(form.startsAt), endsAt: localInputToIso(form.endsAt), location: form.location || undefined,
        link: form.link || undefined, notes: form.notes || undefined, reminderMinutes: form.reminder ? Number(form.reminder) : null, projectId: form.projectId || null,
      };
      return meeting ? workTimeApi.updateMeeting(meeting.id, req) : workTimeApi.createMeeting(req);
    },
    onSuccess: done,
  });
  const remove = useMutation({ mutationFn: () => workTimeApi.removeMeeting(meeting!.id), onSuccess: () => { setDeleting(false); done(); } });
  const endBad = form.startsAt !== '' && form.endsAt !== '' && form.endsAt <= form.startsAt;
  const linkBad = form.link !== '' && !/^https?:\/\//i.test(form.link);
  return (
    <>
      <Modal open={open} onClose={onClose} title={meeting ? 'Edit meeting' : 'New meeting'}
             footer={<>
               {meeting && <Button variant="ghost" className="mr-auto text-danger" onClick={() => setDeleting(true)}>Delete</Button>}
               <Button variant="secondary" onClick={onClose}>Cancel</Button>
               <Button onClick={() => save.mutate()} disabled={!form.title.trim() || !form.startsAt || !form.endsAt || endBad || linkBad} loading={save.isPending}>Save</Button>
             </>}>
        <div className="flex flex-col gap-4">
          <ErrorBanner error={save.error} />
          <Input label="Title" value={form.title} maxLength={150} onChange={(e) => setForm({ ...form, title: e.target.value })} placeholder="Client check-in" />
          <div className="grid grid-cols-2 gap-3">
            <Input label="Starts" type="datetime-local" value={form.startsAt} onChange={(e) => setForm({ ...form, startsAt: e.target.value })} />
            <Input label="Ends" type="datetime-local" value={form.endsAt} onChange={(e) => setForm({ ...form, endsAt: e.target.value })} error={endBad ? 'After the start' : undefined} />
          </div>
          <div className="grid grid-cols-2 gap-3">
            <Input label="Location" value={form.location} maxLength={150} onChange={(e) => setForm({ ...form, location: e.target.value })} placeholder="Room B2 or online" />
            <Input label="Meeting link" value={form.link} maxLength={500} onChange={(e) => setForm({ ...form, link: e.target.value })} placeholder="https://meet..." error={linkBad ? 'Starts with https://' : undefined} />
          </div>
          <div className="grid grid-cols-2 gap-3">
            <Select label="Reminder" value={form.reminder} onChange={(e) => setForm({ ...form, reminder: e.target.value })}>
              {REMINDERS.map((r) => <option key={r.v} value={r.v}>{r.l}</option>)}
            </Select>
            <Select label="Project" value={form.projectId} onChange={(e) => setForm({ ...form, projectId: e.target.value })}>
              <option value="">No project</option>
              {(projects.data ?? []).map((p) => <option key={p.id} value={p.id}>{p.name}</option>)}
            </Select>
          </div>
          <Textarea label="Notes (optional)" rows={3} value={form.notes} onChange={(e) => setForm({ ...form, notes: e.target.value })} />
        </div>
      </Modal>
      <ConfirmDialog open={deleting} title="Delete meeting?" message="Its reminder is cancelled too." loading={remove.isPending}
                     onCancel={() => setDeleting(false)} onConfirm={() => remove.mutate()} />
    </>
  );
}
