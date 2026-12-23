import { useRef, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft, ImagePlus, Pencil, Play, Plus, Sparkles, Trash2 } from 'lucide-react';
import { Badge, Button, Card, ConfirmDialog, EmptyState, ErrorBanner, Modal, PageHeader, Spinner, Textarea } from '@/components/ui';
import { uploadToPresignedUrl } from '@/lib/api';
import { formatDate, isoDate } from '@/lib/format';
import { flashcardApi, intervalLabel, type Flashcard } from '../api';
import { DeckModal } from '../components/DeckModal';
import { GenerateCardsModal } from '../components/GenerateCardsModal';

/** E13-01: the cards of one deck - add, edit, delete, attach an image. */
export function DeckPage() {
  const { id = '' } = useParams();
  const navigate = useNavigate();
  const qc = useQueryClient();
  const deck = useQuery({ queryKey: ['flashcards', 'deck', id], queryFn: () => flashcardApi.deck(id) });
  const cards = useQuery({ queryKey: ['flashcards', 'cards', id], queryFn: () => flashcardApi.cards(id) });
  const [editing, setEditing] = useState<{ card?: Flashcard } | null>(null);
  const [editDeck, setEditDeck] = useState(false);
  const [generating, setGenerating] = useState(false);
  const [deleting, setDeleting] = useState<Flashcard | null>(null);
  const [imageFor, setImageFor] = useState<Flashcard | null>(null);
  const fileInput = useRef<HTMLInputElement>(null);
  const refresh = () => qc.invalidateQueries({ queryKey: ['flashcards'] });
  const remove = useMutation({ mutationFn: (c: Flashcard) => flashcardApi.removeCard(c.id), onSuccess: () => { setDeleting(null); refresh(); } });
  const image = useMutation({
    mutationFn: async ({ card, file }: { card: Flashcard; file: File }) => {
      if (!file.type.startsWith('image/')) throw new Error('Choose an image file.');
      const p = await flashcardApi.imageUploadUrl(card.id, file);
      await uploadToPresignedUrl(p, file);
      return flashcardApi.attachImage(card.id, p.key);
    },
    onSuccess: refresh,
  });

  if (deck.isLoading) return <Spinner />;
  if (!deck.data) return <ErrorBanner error={deck.error} />;
  const d = deck.data;
  const today = isoDate();
  return (
    <div>
      <Link to="/flashcards" className="mb-3 inline-flex items-center gap-1 text-sm text-muted hover:text-fg"><ArrowLeft className="h-4 w-4" /> Decks</Link>
      <PageHeader title={d.name} description={`${d.module ? `${d.module.code} - ` : ''}${d.totalCards} cards, ${d.dueCards} due today`}
                  actions={<>
                    <Button variant="secondary" icon={<Pencil className="h-4 w-4" />} onClick={() => setEditDeck(true)}>Edit deck</Button>
                    <Button variant="secondary" icon={<Plus className="h-4 w-4" />} onClick={() => setEditing({})}>Add card</Button>
                    <Button variant="secondary" icon={<Sparkles className="h-4 w-4" />} onClick={() => setGenerating(true)}>From my notes</Button>
                    <Button icon={<Play className="h-4 w-4" />} disabled={!d.dueCards} onClick={() => navigate(`/flashcards/${id}/review`)}>Review {d.dueCards}</Button>
                  </>} />
      <GenerateCardsModal deck={d} open={generating} onClose={() => setGenerating(false)} />
      <ErrorBanner error={cards.error ?? image.error ?? remove.error} />
      {cards.isLoading ? <Spinner /> : (cards.data ?? []).length === 0 ? (
        <EmptyState title="No cards yet" description="Write a question on the front and the answer on the back, or let DayOra suggest cards from your lecture notes."
                    action={<div className="flex flex-wrap justify-center gap-2"><Button onClick={() => setEditing({})}>Add the first card</Button><Button variant="secondary" icon={<Sparkles className="h-4 w-4" />} onClick={() => setGenerating(true)}>From my notes</Button></div>} />
      ) : (
        <div className="grid gap-3 md:grid-cols-2">
          {cards.data!.map((c) => (
            <Card key={c.id} className="p-4">
              <div className="flex gap-3">
                {c.imageUrl && <img src={c.imageUrl} alt="" className="h-16 w-16 rounded-lg object-cover" />}
                <div className="min-w-0 flex-1">
                  <p className="font-medium">{c.front}</p>
                  <p className="mt-1 text-sm text-muted">{c.back}</p>
                </div>
              </div>
              <div className="mt-3 flex flex-wrap items-center gap-2 text-xs">
                {c.repetitions === 0 && !c.lastReviewedAt ? <Badge tone="brand">New</Badge>
                  : c.dueDate <= today ? <Badge tone="warning">Due</Badge>
                  : <Badge>Next {formatDate(c.dueDate, { day: 'numeric', month: 'short' })} ({intervalLabel(c.intervalDays)})</Badge>}
                <span className="text-muted">ease {c.easeFactor}</span>
                <span className="ml-auto flex gap-1">
                  <Button size="icon" variant="ghost" aria-label="Add image" onClick={() => { setImageFor(c); fileInput.current?.click(); }}><ImagePlus className="h-4 w-4" /></Button>
                  <Button size="icon" variant="ghost" aria-label="Edit card" onClick={() => setEditing({ card: c })}><Pencil className="h-4 w-4" /></Button>
                  <Button size="icon" variant="ghost" aria-label="Delete card" onClick={() => setDeleting(c)}><Trash2 className="h-4 w-4" /></Button>
                </span>
              </div>
            </Card>
          ))}
        </div>
      )}
      <input ref={fileInput} type="file" accept="image/jpeg,image/png,image/webp" className="hidden"
             onChange={(e) => { const f = e.target.files?.[0]; if (f && imageFor) image.mutate({ card: imageFor, file: f }); e.target.value = ''; }} />
      <CardModal deckId={id} state={editing} onClose={() => setEditing(null)} />
      <DeckModal open={editDeck} deck={d} onClose={() => setEditDeck(false)} onDeleted={() => navigate('/flashcards')} />
      <ConfirmDialog open={Boolean(deleting)} title="Delete card?" message={deleting?.front} loading={remove.isPending}
                     onCancel={() => setDeleting(null)} onConfirm={() => deleting && remove.mutate(deleting)} />
    </div>
  );
}

function CardModal({ deckId, state, onClose }: { deckId: string; state: { card?: Flashcard } | null; onClose: () => void }) {
  const qc = useQueryClient();
  const card = state?.card;
  const [form, setForm] = useState({ front: '', back: '' });
  const [key, setKey] = useState<string | null>(null);
  const k = state ? card?.id ?? 'new' : null;
  if (k !== key) { setKey(k); setForm({ front: card?.front ?? '', back: card?.back ?? '' }); }
  const save = useMutation({
    mutationFn: (again: boolean) => (card ? flashcardApi.updateCard(card.id, form) : flashcardApi.addCard(deckId, form)).then(() => again),
    onSuccess: (again) => {
      qc.invalidateQueries({ queryKey: ['flashcards'] });
      if (again) setForm({ front: '', back: '' }); else onClose();
    },
  });
  const valid = form.front.trim() && form.back.trim();
  return (
    <Modal open={Boolean(state)} onClose={onClose} title={card ? 'Edit card' : 'Add card'}
           footer={<>
             <Button variant="secondary" onClick={onClose}>Close</Button>
             {!card && <Button variant="secondary" onClick={() => save.mutate(true)} disabled={!valid} loading={save.isPending}>Save & add another</Button>}
             <Button onClick={() => save.mutate(false)} disabled={!valid} loading={save.isPending}>Save</Button>
           </>}>
      <div className="flex flex-col gap-4">
        <ErrorBanner error={save.error} />
        <Textarea label="Front (question)" rows={3} maxLength={2000} value={form.front} onChange={(e) => setForm({ ...form, front: e.target.value })} />
        <Textarea label="Back (answer)" rows={4} maxLength={4000} value={form.back} onChange={(e) => setForm({ ...form, back: e.target.value })} />
      </div>
    </Modal>
  );
}
