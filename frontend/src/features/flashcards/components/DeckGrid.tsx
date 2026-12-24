import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { Layers, Plus } from 'lucide-react';
import { Badge, Button, Card, EmptyState, ErrorBanner, Spinner } from '@/components/ui';
import { flashcardApi } from '../api';
import { DeckModal } from './DeckModal';
import { textTint } from '@/lib/tint';

/** Decks with due / new counts (E13-01). With moduleId it shows that module's decks. */
export function DeckGrid({ moduleId }: { moduleId?: string }) {
  const { data = [], isLoading, error } = useQuery({ queryKey: ['flashcards', 'decks', moduleId ?? 'all'], queryFn: () => flashcardApi.decks(moduleId) });
  const [creating, setCreating] = useState(false);
  const navigate = useNavigate();
  return (
    <div>
      <div className="mb-4 flex justify-end"><Button icon={<Plus className="h-4 w-4" />} onClick={() => setCreating(true)}>New deck</Button></div>
      <ErrorBanner error={error} />
      {isLoading ? <Spinner /> : data.length === 0 ? (
        <EmptyState icon={<Layers className="h-8 w-8" />} title="No flashcard decks yet" description="Make a deck per module or topic. DayOra schedules each card with spaced repetition." />
      ) : (
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {data.map((d) => (
            <Card key={d.id} className="flex flex-col border-t-4" style={{ borderTopColor: d.module?.color ?? '#64748b' }}>
              <p className="text-xs font-semibold" style={textTint(d.module?.color)}>{d.module?.code ?? 'Topic'}</p>
              <Link to={`/flashcards/${d.id}`} className="mt-1 font-semibold hover:text-brand">{d.name}</Link>
              <p className="mt-1 text-xs text-muted">{d.totalCards} cards</p>
              <div className="mt-3 flex flex-wrap gap-2">
                <Badge tone={d.dueCards ? 'warning' : 'success'}>{d.dueCards} due</Badge>
                {d.newCards > 0 && <Badge tone="brand">{d.newCards} new</Badge>}
              </div>
              <div className="mt-4 flex gap-2">
                <Button size="sm" className="flex-1" disabled={!d.dueCards} onClick={() => navigate(`/flashcards/${d.id}/review`)}>Review</Button>
                <Button size="sm" variant="secondary" onClick={() => navigate(`/flashcards/${d.id}`)}>Cards</Button>
              </div>
            </Card>
          ))}
        </div>
      )}
      <DeckModal open={creating} moduleId={moduleId} onClose={() => setCreating(false)} />
    </div>
  );
}

export function ModuleFlashcardsTab({ moduleId }: { moduleId: string }) {
  return <DeckGrid moduleId={moduleId} />;
}
