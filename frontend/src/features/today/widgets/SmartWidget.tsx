import { Link } from 'react-router-dom';
import { Sparkles } from 'lucide-react';
import { Card, CardHeader } from '@/components/ui';
import { cn } from '@/lib/cn';
import type { SmartTone } from '../api';
import { useToday } from '../hooks';

const TONES: Record<SmartTone, string> = {
  NEUTRAL: 'border-border bg-surface-2/60',
  GOOD: 'border-success/30 bg-success/5',
  WARNING: 'border-warning/40 bg-warning/5',
  DANGER: 'border-danger/40 bg-danger/5',
};

/**
 * Cards from the smart features that are switched on (E20-05). Every card says why it is shown. Without any smart
 * feature the widget renders nothing and the dashboard closes the gap.
 */
export function SmartWidget() {
  const { data } = useToday();
  const cards = data?.smart ?? [];
  if (cards.length === 0) return null;
  return (
    <Card>
      <CardHeader title="For you" icon={<Sparkles className="h-5 w-5" />} />
      <ul className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
        {cards.map((c) => (
          <li key={c.id}>
            <Link to={c.link} className={cn('block h-full rounded-2xl border p-4 transition hover:shadow-md', TONES[c.tone])}>
              <p className="text-sm font-semibold">{c.title}</p>
              {c.value && <p className="mt-1 text-2xl font-bold tracking-tight">{c.value}</p>}
              <p className="mt-1 text-xs text-muted">{c.reason}</p>
            </Link>
          </li>
        ))}
      </ul>
    </Card>
  );
}
