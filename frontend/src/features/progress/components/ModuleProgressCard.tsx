import { Line, LineChart, ResponsiveContainer, Tooltip, YAxis } from 'recharts';
import { TrendingDown, TrendingUp, Minus } from 'lucide-react';
import { Badge, Card, ProgressBar } from '@/components/ui';
import type { ModuleProgress } from '../api';
import { textTint } from '@/lib/tint';

/** Score trend and current standing for one module (E14-01). */
export function ModuleProgressCard({ p }: { p: ModuleProgress }) {
  const Trend = p.trend === 'UP' ? TrendingUp : p.trend === 'DOWN' ? TrendingDown : Minus;
  const data = p.scores.map((s) => ({ name: s.title, score: s.percent }));
  return (
    <Card className="border-l-4" style={{ borderLeftColor: p.module.color }}>
      <div className="flex items-start gap-2">
        <div className="min-w-0 flex-1">
          <p className="text-xs font-semibold" style={textTint(p.module.color)}>{p.module.code} - {p.credits} credits</p>
          <h3 className="font-semibold leading-snug" title={p.module.name}>{p.module.name}</h3>
        </div>
        {p.result ? <Badge tone="success">Final {p.result.letter}</Badge> : p.currentLetter && <Badge tone="brand">On track for {p.currentLetter}</Badge>}
      </div>
      <div className="mt-3 flex items-end gap-3">
        <p className="text-3xl font-bold">{p.currentAverage != null ? `${p.currentAverage}%` : '-'}</p>
        {p.trend && <span className={p.trend === 'DOWN' ? 'text-danger' : p.trend === 'UP' ? 'text-success' : 'text-muted'}><Trend className="h-5 w-5" aria-label={`Trend ${p.trend.toLowerCase()}`} /></span>}
        <p className="pb-1 text-xs text-muted">weighted average of {p.scores.length} graded item{p.scores.length === 1 ? '' : 's'}</p>
      </div>
      {data.length > 1 && (
        <div className="mt-2 h-16">
          <ResponsiveContainer width="100%" height="100%">
            <LineChart data={data}>
              <YAxis domain={[0, 100]} hide />
              <Tooltip formatter={(v) => `${v}%`} />
              <Line type="monotone" dataKey="score" stroke={p.module.color} strokeWidth={2} dot={{ r: 3 }} />
            </LineChart>
          </ResponsiveContainer>
        </div>
      )}
      <div className="mt-3">
        <ProgressBar value={Math.min(100, p.gradedWeight)} label={`${p.module.code} graded weight`} />
        <p className="mt-1 text-xs text-muted">{p.gradedWeight}% of the module mark is graded so far</p>
      </div>
    </Card>
  );
}
