import { useState } from 'react';
import { useMutation, useQuery } from '@tanstack/react-query';
import { Calculator, Target } from 'lucide-react';
import { Button, Card, CardHeader, ErrorBanner, Input, Select, StatCard } from '@/components/ui';
import { fmtGpa, progressApi, type ModuleProgress } from '../api';

/** What-if grades for modules without results, and the grade needed for a target GPA (E14-03). */
export function WhatIfView({ modules }: { modules: ModuleProgress[] }) {
  const scale = useQuery({ queryKey: ['progress', 'scale'], queryFn: progressApi.scale });
  const open = modules.filter((m) => !m.result);
  const [expected, setExpected] = useState<Record<string, string>>({});
  const [target, setTarget] = useState('');
  const predict = useMutation({
    mutationFn: () => progressApi.predict({
      expected: open.map((m) => ({ moduleId: m.module.id, letter: expected[m.module.id] ?? m.currentLetter ?? '' })).filter((e) => e.letter),
      targetGpa: target ? Number(target) : undefined,
    }),
  });
  const r = predict.data;
  return (
    <div className="flex flex-col gap-6">
      <Card>
        <CardHeader title="What if..." subtitle="Pick the grade you expect in each module. We start from your current average." icon={<Calculator className="h-5 w-5" />} />
        {open.length === 0 ? <p className="text-sm text-muted">Every module already has a final grade.</p> : (
          <ul className="divide-y divide-border">
            {open.map((m) => (
              <li key={m.module.id} className="flex items-center gap-3 py-2 text-sm">
                <span className="min-w-0 flex-1"><strong>{m.module.code}</strong> <span className="text-muted">{m.credits} cr{m.currentAverage != null ? ` - now ${m.currentAverage}%` : ''}</span></span>
                <div className="w-28">
                  <Select aria-label={`Expected grade for ${m.module.code}`} value={expected[m.module.id] ?? m.currentLetter ?? ''} onChange={(e) => setExpected({ ...expected, [m.module.id]: e.target.value })}>
                    <option value="">Skip</option>
                    {(scale.data ?? []).map((b) => <option key={b.letter} value={b.letter}>{b.letter}</option>)}
                  </Select>
                </div>
              </li>
            ))}
          </ul>
        )}
        <div className="mt-4 flex flex-wrap items-end gap-3">
          <div className="w-40"><Input label="Target GPA (optional)" type="number" min="0" max="4.5" step="0.01" value={target} onChange={(e) => setTarget(e.target.value)} /></div>
          <Button onClick={() => predict.mutate()} loading={predict.isPending}>Predict</Button>
        </div>
      </Card>
      <ErrorBanner error={predict.error} />
      {r && (
        <div className="grid gap-4 sm:grid-cols-3">
          <StatCard label="Predicted semester GPA" value={fmtGpa(r.semesterGpa)} />
          <StatCard label="Predicted cumulative GPA" value={fmtGpa(r.cumulativeGpa)} />
          {r.targetGpa != null && (
            <StatCard label={`To reach ${r.targetGpa.toFixed(2)}`} icon={<Target className="h-5 w-5" />} tone={r.achievable ? 'success' : 'danger'}
                      value={r.achievable ? `${r.requiredLetter ?? fmtGpa(r.requiredPoints)} average` : 'Not reachable'}
                      hint={r.achievable ? `${fmtGpa(r.requiredPoints)} points across ${r.remainingCredits} remaining credits` : `Even straight top grades in ${r.remainingCredits} credits are not enough`} />
          )}
        </div>
      )}
    </div>
  );
}
