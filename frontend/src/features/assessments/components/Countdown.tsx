import { Clock } from 'lucide-react';
import { Badge } from '@/components/ui';
import { countdown, URGENCY_TONE } from '../api';
import { useNow } from './useNow';

/** Ticking "3 days 4 hours" badge, red within 48 hours (E10-04). */
export function CountdownBadge({ dueAt }: { dueAt: string }) {
  const now = useNow();
  const c = countdown(dueAt, now);
  return (
    <Badge tone={URGENCY_TONE[c.urgency]}>
      <Clock className="mr-1 inline h-3 w-3" aria-hidden />{c.urgency === 'OVERDUE' ? c.text : `${c.text} left`}
    </Badge>
  );
}
