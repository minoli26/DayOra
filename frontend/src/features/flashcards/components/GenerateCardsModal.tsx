import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Check, FileText, Sparkles, Wand2 } from 'lucide-react';
import { Badge, Button, ErrorBanner, Input, Modal, Spinner, Textarea } from '@/components/ui';
import { cn } from '@/lib/cn';
import { materialsApi } from '@/features/materials/api';
import { flashcardApi, type CardSuggestion, type Deck } from '../api';

interface Draft extends CardSuggestion { keep: boolean }

/** E13-02 cards suggested from lecture notes; the student reviews and edits them before saving. */
export function GenerateCardsModal({ deck, open, onClose }: { deck: Deck; open: boolean; onClose: () => void }) {
  const qc = useQueryClient();
  const moduleId = deck.module?.id;
  const materials = useQuery({ queryKey: ['materials', moduleId ?? 'all'], queryFn: () => materialsApi.list(moduleId), enabled: open });
  const indexes = useQuery({ queryKey: ['materials', 'indexes', moduleId ?? 'all'], queryFn: () => materialsApi.indexes(moduleId), enabled: open });
  const ready = new Set((indexes.data ?? []).filter((i) => i.status === 'READY').map((i) => i.materialId));
  const files = (materials.data ?? []).filter((m) => ready.has(m.id));
  const [selected, setSelected] = useState<string[]>([]);
  const [topic, setTopic] = useState('');
  const [drafts, setDrafts] = useState<Draft[] | null>(null);
  const [ai, setAi] = useState(false);

  const suggest = useMutation({
    mutationFn: () => flashcardApi.suggest(deck.id, { materialIds: selected, topic: topic.trim() || undefined, count: 12 }),
    onSuccess: (r) => { setAi(r.ai); setDrafts(r.cards.map((c) => ({ ...c, keep: !c.duplicate }))); },
  });
  const save = useMutation({
    mutationFn: () => flashcardApi.saveBatch(deck.id, drafts!.filter((d) => d.keep).map((d) => ({ front: d.front.trim(), back: d.back.trim() }))),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['flashcards'] }); close(); },
  });
  const close = () => { setDrafts(null); setSelected([]); setTopic(''); suggest.reset(); save.reset(); onClose(); };
  const edit = (i: number, patch: Partial<Draft>) => setDrafts((ds) => ds!.map((d, j) => (j === i ? { ...d, ...patch } : d)));
  const kept = drafts?.filter((d) => d.keep && d.front.trim() && d.back.trim()).length ?? 0;

  return (
    <Modal open={open} onClose={close} size="lg" title="Cards from your notes"
           description={drafts ? 'Edit anything, untick what you do not want, then save.' : 'Pick lecture files or a topic. You check every card before it is saved.'}
           footer={drafts ? (
             <>
               <Button variant="secondary" onClick={() => setDrafts(null)}>Back</Button>
               <Button icon={<Check className="h-4 w-4" />} loading={save.isPending} disabled={kept === 0} onClick={() => save.mutate()}>Save {kept} {kept === 1 ? 'card' : 'cards'}</Button>
             </>
           ) : (
             <Button icon={<Wand2 className="h-4 w-4" />} loading={suggest.isPending} disabled={!moduleId && selected.length === 0} onClick={() => suggest.mutate()}>Suggest cards</Button>
           )}>
      <ErrorBanner error={suggest.error ?? save.error} />
      {!drafts ? (
        <div className="flex flex-col gap-4">
          {materials.isLoading || indexes.isLoading ? <Spinner /> : files.length === 0 ? (
            <p className="rounded-xl bg-surface-2 p-3 text-sm text-muted">{moduleId ? 'No lecture files of this module are ready yet. Upload them under Materials.' : 'Link this deck to a module to use its lecture files.'}</p>
          ) : (
            <div>
              <p className="mb-1.5 text-sm font-medium">Files <span className="font-normal text-muted">(none selected = all)</span></p>
              <div className="flex flex-wrap gap-2">
                {files.map((m) => {
                  const on = selected.includes(m.id);
                  return (
                    <button key={m.id} type="button" aria-pressed={on} onClick={() => setSelected((s) => (on ? s.filter((x) => x !== m.id) : [...s, m.id]))}
                            className={cn('inline-flex items-center gap-1.5 rounded-full border px-3 py-1.5 text-sm transition',
                              on ? 'border-indigo-500 bg-indigo-500/15 font-semibold text-indigo-700 dark:text-indigo-300' : 'border-border hover:border-indigo-400')}>
                      {on ? <Check className="h-3.5 w-3.5" aria-hidden /> : <FileText className="h-3.5 w-3.5" aria-hidden />}{m.title}
                    </button>
                  );
                })}
              </div>
            </div>
          )}
          <Input label="Topic (optional)" placeholder="e.g. hashing" value={topic} maxLength={200} onChange={(e) => setTopic(e.target.value)} />
        </div>
      ) : drafts.length === 0 ? (
        <p className="text-sm text-muted">No definitions or facts were found for cards. Try other files or a topic.</p>
      ) : (
        <div className="flex flex-col gap-3">
          <p className="flex items-center gap-2 text-sm text-muted">
            {ai ? <><Sparkles className="h-4 w-4 text-indigo-600" aria-hidden />Written by AI from your notes</> : <><FileText className="h-4 w-4" aria-hidden />Taken from definitions in your notes</>}
          </p>
          <ul className="flex max-h-[55vh] flex-col gap-3 overflow-y-auto pr-1">
            {drafts.map((d, i) => (
              <li key={i} className={cn('rounded-2xl border p-3 transition', d.keep ? 'border-indigo-500/40 bg-indigo-500/5' : 'border-border opacity-60')}>
                <div className="mb-2 flex items-center gap-2">
                  <input type="checkbox" checked={d.keep} onChange={(e) => edit(i, { keep: e.target.checked })} aria-label={`Keep card ${i + 1}`} className="h-4 w-4 accent-indigo-600" />
                  <span className="text-xs font-semibold text-muted">Card {i + 1}</span>
                  {d.duplicate && <Badge tone="warning">Already in deck</Badge>}
                  {d.source && <span className="ml-auto truncate text-xs text-muted">{d.source.title} · p. {d.source.page}</span>}
                </div>
                <div className="grid gap-2 sm:grid-cols-2">
                  <Textarea label="Front" rows={2} value={d.front} maxLength={2000} onChange={(e) => edit(i, { front: e.target.value })} />
                  <Textarea label="Back" rows={2} value={d.back} maxLength={4000} onChange={(e) => edit(i, { back: e.target.value })} />
                </div>
              </li>
            ))}
          </ul>
        </div>
      )}
    </Modal>
  );
}
