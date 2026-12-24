import { useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft, PartyPopper, RotateCw } from 'lucide-react';
import { Button, Card, EmptyState, ErrorBanner, ProgressBar, Spinner } from '@/components/ui';
import { cn } from '@/lib/cn';
import { flashcardApi, intervalLabel, RATING_LABEL, sm2, type Rating } from '../api';

const RATINGS: { rating: Rating; className: string }[] = [
  { rating: 'AGAIN', className: 'bg-danger text-white dark:text-slate-950' },
  { rating: 'HARD', className: 'bg-warning text-white dark:text-slate-950' },
  { rating: 'GOOD', className: 'bg-brand text-brand-fg' },
  { rating: 'EASY', className: 'bg-success text-white dark:text-slate-950' },
];

/** E13-03: review due cards; the rating schedules the next review with SM-2. */
export function ReviewPage() {
  const { id = '' } = useParams();
  const qc = useQueryClient();
  const { data, isLoading, error } = useQuery({ queryKey: ['flashcards', 'review', id], queryFn: () => flashcardApi.due(id), staleTime: Infinity });
  const [index, setIndex] = useState(0);
  const [flipped, setFlipped] = useState(false);
  const [counts, setCounts] = useState<Record<Rating, number>>({ AGAIN: 0, HARD: 0, GOOD: 0, EASY: 0 });
  const [again, setAgain] = useState<string[]>([]);
  const review = useMutation({
    mutationFn: ({ cardId, rating }: { cardId: string; rating: Rating }) => flashcardApi.review(cardId, rating),
    onSuccess: (_, { cardId, rating }) => {
      setCounts((c) => ({ ...c, [rating]: c[rating] + 1 }));
      if (rating === 'AGAIN') setAgain((a) => [...a, cardId]);
      setFlipped(false);
      setIndex((i) => i + 1);
      qc.invalidateQueries({ queryKey: ['flashcards', 'decks'] });
    },
  });

  if (isLoading) return <Spinner />;
  const cards = data ?? [];
  const card = cards[index];
  const done = cards.length > 0 && index >= cards.length;

  return (
    <div className="mx-auto max-w-2xl">
      <Link to={`/flashcards/${id}`} className="mb-3 inline-flex items-center gap-1 text-sm text-muted hover:text-fg"><ArrowLeft className="h-4 w-4" /> Back to deck</Link>
      <ErrorBanner error={error ?? review.error} />
      {cards.length === 0 ? <EmptyState title="Nothing due" description="All cards in this deck are scheduled for later. Come back tomorrow." /> : done ? (
        <Card className="text-center">
          <PartyPopper className="mx-auto h-10 w-10 text-brand" />
          <h2 className="mt-2 text-xl font-bold">Review done</h2>
          <p className="mt-1 text-sm text-muted">{cards.length} cards - Again {counts.AGAIN}, Hard {counts.HARD}, Good {counts.GOOD}, Easy {counts.EASY}</p>
          {again.length > 0 && <p className="mt-2 text-sm">{again.length} card{again.length === 1 ? '' : 's'} will come back tomorrow.</p>}
          <Link to="/flashcards"><Button className="mt-4">Back to decks</Button></Link>
        </Card>
      ) : (
        <>
          <ProgressBar value={(index / cards.length) * 100} label="Review progress" />
          <p className="mb-4 mt-1 text-xs text-muted">Card {index + 1} of {cards.length}</p>
          <button type="button" onClick={() => setFlipped(!flipped)} aria-label={flipped ? 'Show question' : 'Show answer'}
                  className="block min-h-[260px] w-full rounded-3xl border border-border bg-surface p-8 text-left shadow-pop transition hover:shadow-lg">
            <p className="text-xs font-semibold uppercase tracking-wide text-muted">{flipped ? 'Answer' : 'Question'}</p>
            {card.imageUrl && !flipped && <img src={card.imageUrl} alt="" className="mt-3 max-h-40 rounded-xl" />}
            <p className="mt-3 whitespace-pre-wrap text-xl font-semibold">{flipped ? card.back : card.front}</p>
            {!flipped && <p className="mt-6 flex items-center gap-1 text-sm text-muted"><RotateCw className="h-4 w-4" /> Tap to show the answer</p>}
          </button>
          {flipped && (
            <div className="mt-4 grid grid-cols-4 gap-2">
              {RATINGS.map(({ rating, className }) => (
                <button key={rating} type="button" disabled={review.isPending} onClick={() => review.mutate({ cardId: card.id, rating })}
                        className={cn('rounded-2xl px-2 py-3 text-sm font-semibold shadow-sm transition hover:brightness-110 disabled:opacity-60', className)}>
                  {RATING_LABEL[rating]}
                  <span className="block text-xs font-normal opacity-90">{intervalLabel(sm2(card, rating).intervalDays)}</span>
                </button>
              ))}
            </div>
          )}
        </>
      )}
    </div>
  );
}
