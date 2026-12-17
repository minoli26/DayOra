import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Button, ConfirmDialog, ErrorBanner, Input, Modal, Select, Textarea } from '@/components/ui';
import { studyApi, studyKeys } from '@/features/study/api';
import { flashcardApi, type Deck } from '../api';

/** Create / edit a deck for a module or a free topic (E13-01). */
export function DeckModal({ open, deck, moduleId, onClose, onDeleted }: { open: boolean; deck?: Deck; moduleId?: string; onClose: () => void; onDeleted?: () => void }) {
  const qc = useQueryClient();
  const modules = useQuery({ queryKey: studyKeys.modules(), queryFn: () => studyApi.modules(), enabled: open && !moduleId });
  const init = () => ({ name: deck?.name ?? '', moduleId: deck?.module?.id ?? moduleId ?? '', description: deck?.description ?? '' });
  const [form, setForm] = useState(init);
  const [key, setKey] = useState<string | null>(null);
  const k = open ? deck?.id ?? 'new' : null;
  if (k !== key) { setKey(k); setForm(init()); }
  const [deleting, setDeleting] = useState(false);
  const done = () => { qc.invalidateQueries({ queryKey: ['flashcards'] }); onClose(); };
  const save = useMutation({
    mutationFn: () => {
      const req = { name: form.name.trim(), moduleId: form.moduleId || undefined, description: form.description || undefined };
      return deck ? flashcardApi.updateDeck(deck.id, req) : flashcardApi.createDeck(req);
    },
    onSuccess: done,
  });
  const remove = useMutation({ mutationFn: () => flashcardApi.removeDeck(deck!.id), onSuccess: () => { setDeleting(false); done(); onDeleted?.(); } });
  return (
    <>
      <Modal open={open} onClose={onClose} title={deck ? 'Edit deck' : 'New deck'}
             footer={<>
               {deck && <Button variant="ghost" className="mr-auto text-danger" onClick={() => setDeleting(true)}>Delete</Button>}
               <Button variant="secondary" onClick={onClose}>Cancel</Button>
               <Button onClick={() => save.mutate()} disabled={!form.name.trim()} loading={save.isPending}>Save</Button>
             </>}>
        <div className="flex flex-col gap-4">
          <ErrorBanner error={save.error} />
          <Input label="Deck name" value={form.name} maxLength={120} onChange={(e) => setForm({ ...form, name: e.target.value })} placeholder="e.g. Design patterns" />
          {!moduleId && (
            <Select label="Module (optional)" value={form.moduleId} onChange={(e) => setForm({ ...form, moduleId: e.target.value })}>
              <option value="">No module - a free topic</option>
              {(modules.data ?? []).map((m) => <option key={m.id} value={m.id}>{m.code} - {m.name}</option>)}
            </Select>
          )}
          <Textarea label="Description (optional)" rows={2} value={form.description} onChange={(e) => setForm({ ...form, description: e.target.value })} />
        </div>
      </Modal>
      <ConfirmDialog open={deleting} title="Delete deck?" message="All its cards and review history are deleted." loading={remove.isPending}
                     onCancel={() => setDeleting(false)} onConfirm={() => remove.mutate()} />
    </>
  );
}
