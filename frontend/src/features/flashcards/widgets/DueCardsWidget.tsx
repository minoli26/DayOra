import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { CalendarCheck, CalendarPlus, Layers } from 'lucide-react';
import { Badge, Button, Card, CardHeader } from '@/components/ui';
import { formatTime } from '@/lib/format';
import { flashcardApi, reviewsKey } from '../api';

/** "X cards due" on Today, with a review planned in a free slot (E13-03, E13-04). */
export function DueCardsWidget() {
  const qc = useQueryClient();
  const { data } = useQuery({ queryKey: reviewsKey, queryFn: flashcardApi.reviews });
  const plan = useMutation({ mutationFn: flashcardApi.planReview, onSuccess: () => { qc.invalidateQueries({ queryKey: ['flashcards'] }); qc.invalidateQueries({ queryKey: ['today'] }); } });
  const due = data?.due ?? 0;
  return (
    <Card>
      <CardHeader title="Flashcards" icon={<Layers className="h-5 w-5" />}
                  action={due > 0 ? <Badge tone={due >= 40 ? 'warning' : 'brand'}>{due} due</Badge> : <Link to="/flashcards" className="text-sm text-brand">Decks</Link>} />
      <p className="text-2xl font-bold">{due} <span className="text-sm font-medium text-muted">{due === 1 ? 'card due' : 'cards due'}</span></p>
      <p className="text-xs text-muted">{due ? 'A few minutes now keeps them fresh.' : 'No cards due. Nice work!'}</p>
      {data?.planned ? (
        <p className="mt-3 flex items-center gap-1.5 text-sm font-medium text-success"><CalendarCheck className="h-4 w-4" aria-hidden />Review at {formatTime(data.planned.plannedStart)} · {data.planned.plannedMinutes} min</p>
      ) : due > 0 && (
        <div className="mt-3 flex flex-wrap gap-2">
          <Link to="/flashcards"><Button size="sm">Review now</Button></Link>
          <Button size="sm" variant="secondary" icon={<CalendarPlus className="h-4 w-4" />} loading={plan.isPending} onClick={() => plan.mutate()}>Plan it</Button>
        </div>
      )}
    </Card>
  );
}
