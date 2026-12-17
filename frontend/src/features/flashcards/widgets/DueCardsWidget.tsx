import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { Layers } from 'lucide-react';
import { Card, CardHeader } from '@/components/ui';
import { flashcardApi } from '../api';

/** Cards due for review today (E13-03). */
export function DueCardsWidget() {
  const { data } = useQuery({ queryKey: ['flashcards', 'due-count'], queryFn: flashcardApi.dueCount });
  const due = data?.due ?? 0;
  return (
    <Card>
      <CardHeader title="Flashcards" icon={<Layers className="h-5 w-5" />} action={<Link to="/flashcards" className="text-sm text-brand">Review</Link>} />
      <p className="text-2xl font-bold">{due}</p>
      <p className="text-xs text-muted">{due ? 'cards due today - a few minutes keeps them fresh' : 'No cards due. Nice work!'}</p>
    </Card>
  );
}
