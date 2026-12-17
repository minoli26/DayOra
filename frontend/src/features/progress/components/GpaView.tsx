import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Award, Settings2 } from 'lucide-react';
import { Badge, Button, Card, CardHeader, ErrorBanner, Select, Spinner, StatCard } from '@/components/ui';
import { fmtGpa, progressApi, type ModuleProgress } from '../api';
import { GradeScaleModal } from './GradeScaleModal';

/** Semester and cumulative GPA; enter final grades per module (E14-02). */
export function GpaView({ modules }: { modules: ModuleProgress[] }) {
  const qc = useQueryClient();
  const gpa = useQuery({ queryKey: ['progress', 'gpa'], queryFn: progressApi.gpa });
  const scale = useQuery({ queryKey: ['progress', 'scale'], queryFn: progressApi.scale });
  const [editingScale, setEditingScale] = useState(false);
  const refresh = () => qc.invalidateQueries({ queryKey: ['progress'] });
  const setResult = useMutation({ mutationFn: async ({ id, letter }: { id: string; letter: string }) => { if (letter) await progressApi.setResult(id, { letter }); else await progressApi.clearResult(id); }, onSuccess: refresh });
  if (gpa.isLoading) return <Spinner />;
  const g = gpa.data;
  return (
    <div className="flex flex-col gap-6">
      <ErrorBanner error={gpa.error ?? setResult.error} />
      <div className="grid gap-4 sm:grid-cols-3">
        <StatCard label="Cumulative GPA" value={fmtGpa(g?.cumulativeGpa)} icon={<Award className="h-5 w-5" />} hint={`${g?.totalCredits ?? 0} graded credits`} />
        {(g?.semesters ?? []).slice(0, 2).map((s) => (
          <StatCard key={s.id} label={`${s.name}${s.active ? ' (current)' : ''}`} value={fmtGpa(s.gpa)} hint={`${s.gradedCredits} of ${s.credits} credits graded`} />
        ))}
      </div>
      <Card>
        <CardHeader title="Final grades" subtitle="Enter the grade on your results sheet to update the GPA"
                    action={<Button size="sm" variant="secondary" icon={<Settings2 className="h-3.5 w-3.5" />} onClick={() => setEditingScale(true)}>Grade scale</Button>} />
        <ul className="divide-y divide-border">
          {modules.map((p) => (
            <li key={p.module.id} className="flex flex-wrap items-center gap-3 py-3 text-sm">
              <span className="h-6 w-1 rounded-full" style={{ backgroundColor: p.module.color }} aria-hidden />
              <span className="min-w-0 flex-1"><strong>{p.module.code}</strong> {p.module.name} <span className="text-muted">- {p.credits} cr</span></span>
              {p.result && <Badge tone="success">{p.result.points.toFixed(1)} pts</Badge>}
              <div className="w-28">
                <Select aria-label={`Grade for ${p.module.code}`} value={p.result?.letter ?? ''} onChange={(e) => setResult.mutate({ id: p.module.id, letter: e.target.value })}>
                  <option value="">No result</option>
                  {(scale.data ?? []).map((b) => <option key={b.letter} value={b.letter}>{b.letter}</option>)}
                </Select>
              </div>
            </li>
          ))}
        </ul>
      </Card>
      <GradeScaleModal open={editingScale} onClose={() => setEditingScale(false)} />
    </div>
  );
}
