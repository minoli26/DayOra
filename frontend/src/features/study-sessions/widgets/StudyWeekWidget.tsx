import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { Timer } from 'lucide-react';
import { Card, CardHeader, ProgressBar } from '@/components/ui';
import { minutesLabel, studySessionApi } from '../api';

/** This week's planned vs actual study on the Today page (E11-04). */
export function StudyWeekWidget() {
  const { data } = useQuery({ queryKey: ['study-sessions', 'stats', 1], queryFn: () => studySessionApi.stats(1) });
  const week = data?.weeks[0];
  const pct = week && week.plannedMinutes ? Math.min(100, (week.actualMinutes / week.plannedMinutes) * 100) : 0;
  return (
    <Card>
      <CardHeader title="Study this week" icon={<Timer className="h-5 w-5" />} action={<Link to="/study-sessions" className="text-sm text-brand">Open</Link>} />
      {!week ? <p className="text-sm text-muted">Loading...</p> : (
        <>
          <p className="text-2xl font-bold">{minutesLabel(week.actualMinutes)}</p>
          <p className="mb-2 text-xs text-muted">of {minutesLabel(week.plannedMinutes)} planned - streak {data?.streakDays ?? 0} days</p>
          <ProgressBar value={pct} label="Study plan progress" tone={pct >= 80 ? 'success' : 'brand'} />
        </>
      )}
    </Card>
  );
}
