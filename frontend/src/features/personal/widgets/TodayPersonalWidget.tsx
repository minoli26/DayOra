import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { Sprout } from 'lucide-react';
import { Card, CardHeader } from '@/components/ui';
import { personalApi } from '../api';

/** Habits still to check in and routine steps left today (E17-03, E17-04). */
export function TodayPersonalWidget() {
  const habits = useQuery({ queryKey: ['personal', 'habits'], queryFn: personalApi.habits });
  const routines = useQuery({ queryKey: ['personal', 'routines', 'today'], queryFn: () => personalApi.today() });
  const left = (habits.data ?? []).filter((h) => !h.doneToday);
  const best = Math.max(0, ...(habits.data ?? []).map((h) => h.currentStreak));
  const stepsLeft = (routines.data ?? []).reduce((s, r) => s + r.steps.filter((x) => !x.done).length, 0);
  return (
    <Card>
      <CardHeader title="Personal today" icon={<Sprout className="h-5 w-5" />} action={<Link to="/habits" className="text-sm text-brand">Habits</Link>} />
      <p className="text-2xl font-bold">{left.length} <span className="text-sm font-normal text-muted">habit{left.length === 1 ? '' : 's'} to check in</span></p>
      <p className="text-xs text-muted">{stepsLeft > 0 ? `${stepsLeft} routine step${stepsLeft === 1 ? '' : 's'} left` : 'Routines done for today'}{best > 0 ? ` - best streak ${best} days` : ''}</p>
    </Card>
  );
}
