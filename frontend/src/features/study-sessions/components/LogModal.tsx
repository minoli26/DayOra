import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Star } from 'lucide-react';
import { Button, ConfirmDialog, ErrorBanner, Input, Modal, Select, Textarea } from '@/components/ui';
import { cn } from '@/lib/cn';
import { isoToLocalInput, localInputToIso } from '@/lib/format';
import { studyApi, studyKeys } from '@/features/study/api';
import { studySessionApi, type LogSource, type StudyLog } from '../api';

export interface LogDraft {
  moduleId?: string;
  sessionId?: string | null;
  startedAt?: string;
  durationMinutes?: number;
  pomodoros?: number;
  source?: LogSource;
}

/** Add / edit a study log with an optional focus rating (E11-03). Also used when the Pomodoro timer finishes. */
export function LogModal({ open, log, draft, onClose, onSaved }: { open: boolean; log?: StudyLog; draft?: LogDraft; onClose: () => void; onSaved?: () => void }) {
  const qc = useQueryClient();
  const modules = useQuery({ queryKey: studyKeys.modules(), queryFn: () => studyApi.modules(), enabled: open });
  const init = () => ({
    moduleId: log?.module?.id ?? draft?.moduleId ?? '',
    startedAt: isoToLocalInput(log?.startedAt ?? draft?.startedAt ?? new Date(Date.now() - 3600_000).toISOString()),
    durationMinutes: String(log?.durationMinutes ?? draft?.durationMinutes ?? 60),
    focusRating: log?.focusRating ?? 0,
    notes: log?.notes ?? '',
  });
  const [form, setForm] = useState(init);
  const [key, setKey] = useState<string | null>(null);
  const k = open ? log?.id ?? `new-${draft?.startedAt ?? ''}` : null;
  if (k !== key) { setKey(k); setForm(init()); }
  const moduleChoice = form.moduleId || modules.data?.[0]?.id || '';
  const [deleting, setDeleting] = useState(false);
  const done = () => { qc.invalidateQueries({ queryKey: ['study-sessions'] }); qc.invalidateQueries({ queryKey: ['study'] }); onSaved?.(); onClose(); };
  const save = useMutation({
    mutationFn: () => {
      const req = {
        moduleId: moduleChoice, sessionId: log?.sessionId ?? draft?.sessionId ?? undefined, startedAt: localInputToIso(form.startedAt),
        durationMinutes: Number(form.durationMinutes), source: log?.source ?? draft?.source ?? 'MANUAL', pomodoros: log?.pomodoros ?? draft?.pomodoros ?? 0,
        focusRating: form.focusRating || undefined, notes: form.notes || undefined,
      };
      return log ? studySessionApi.updateLog(log.id, req) : studySessionApi.log(req);
    },
    onSuccess: done,
  });
  const remove = useMutation({ mutationFn: () => studySessionApi.removeLog(log!.id), onSuccess: () => { setDeleting(false); done(); } });
  const minutes = Number(form.durationMinutes);

  return (
    <>
      <Modal open={open} onClose={onClose} title={log ? 'Edit study log' : 'Log study time'}
             footer={<>
               {log && <Button variant="ghost" className="mr-auto text-danger" onClick={() => setDeleting(true)}>Delete</Button>}
               <Button variant="secondary" onClick={onClose}>Cancel</Button>
               <Button onClick={() => save.mutate()} disabled={!moduleChoice || !(minutes >= 1 && minutes <= 720) || !form.startedAt} loading={save.isPending}>Save</Button>
             </>}>
        <div className="flex flex-col gap-4">
          <ErrorBanner error={save.error} />
          <Select label="Module" value={moduleChoice} onChange={(e) => setForm({ ...form, moduleId: e.target.value })}>
            {(modules.data ?? []).map((m) => <option key={m.id} value={m.id}>{m.code} - {m.name}</option>)}
          </Select>
          <div className="grid grid-cols-2 gap-3">
            <Input label="Started" type="datetime-local" value={form.startedAt} onChange={(e) => setForm({ ...form, startedAt: e.target.value })} />
            <Input label="Minutes" type="number" min="1" max="720" value={form.durationMinutes} onChange={(e) => setForm({ ...form, durationMinutes: e.target.value })} />
          </div>
          <fieldset>
            <legend className="label">How focused were you?</legend>
            <div className="flex gap-1">
              {[1, 2, 3, 4, 5].map((n) => (
                <button key={n} type="button" aria-label={`Focus ${n} of 5`} aria-pressed={form.focusRating === n}
                        onClick={() => setForm({ ...form, focusRating: form.focusRating === n ? 0 : n })}>
                  <Star className={cn('h-7 w-7 transition', n <= form.focusRating ? 'fill-warning text-warning' : 'text-muted')} />
                </button>
              ))}
            </div>
          </fieldset>
          <Textarea label="Notes (optional)" rows={2} value={form.notes} onChange={(e) => setForm({ ...form, notes: e.target.value })} />
        </div>
      </Modal>
      <ConfirmDialog open={deleting} title="Delete this log?" message="The time is removed from your statistics." loading={remove.isPending}
                     onCancel={() => setDeleting(false)} onConfirm={() => remove.mutate()} />
    </>
  );
}
