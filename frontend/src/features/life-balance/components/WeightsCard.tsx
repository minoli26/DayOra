import { useEffect, useState } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { SlidersHorizontal } from 'lucide-react';
import { Button, Card, CardHeader } from '@/components/ui';
import { DIMENSIONS, ORDER, lifeBalanceApi, lifeBalanceKey, type Weights } from '../api';

const PRESETS: { name: string; w: Weights }[] = [
  { name: 'Equal', w: { financial: 25, productivity: 25, learning: 25, wellbeing: 25 } },
  { name: 'Exam season', w: { financial: 15, productivity: 25, learning: 40, wellbeing: 20 } },
  { name: 'Saving up', w: { financial: 40, productivity: 20, learning: 20, wellbeing: 20 } },
  { name: 'Look after me', w: { financial: 20, productivity: 20, learning: 20, wellbeing: 40 } },
];

/** E26-02 custom weights: what matters most to you right now. */
export function WeightsCard({ weights }: { weights: Weights }) {
  const [w, setW] = useState<Weights>(weights);
  useEffect(() => setW(weights), [weights]);
  const qc = useQueryClient();
  const save = useMutation({
    mutationFn: lifeBalanceApi.saveWeights,
    onSuccess: (data) => qc.setQueryData(lifeBalanceKey, data),
  });
  const total = w.financial + w.productivity + w.learning + w.wellbeing;
  const changed = ORDER.some((d) => w[DIMENSIONS[d].key] !== weights[DIMENSIONS[d].key]);
  return (
    <Card>
      <CardHeader title="What matters most" subtitle="Weights decide how much each area counts. They must add up to 100%." icon={<SlidersHorizontal className="h-5 w-5" />} />
      <div className="mt-2 flex flex-wrap gap-2">
        {PRESETS.map((p) => (
          <button key={p.name} type="button" onClick={() => setW(p.w)}
            className="rounded-full border border-border px-3 py-1 text-xs font-semibold transition hover:border-brand/50 hover:bg-surface-2">
            {p.name}
          </button>
        ))}
      </div>
      <div className="mt-4 space-y-4">
        {ORDER.map((d) => {
          const m = DIMENSIONS[d];
          return (
            <label key={d} className="block">
              <span className="flex justify-between text-sm"><span className="font-medium">{m.label}</span><span className="font-bold tabular-nums">{w[m.key]}%</span></span>
              <input type="range" min={0} max={100} step={5} value={w[m.key]} aria-label={`${m.label} weight`}
                onChange={(e) => setW({ ...w, [m.key]: Number(e.target.value) })}
                className="mt-1 w-full" style={{ accentColor: m.color }} />
            </label>
          );
        })}
      </div>
      <div className="mt-5 flex items-center justify-between gap-3">
        <p className={`text-sm font-semibold ${total === 100 ? 'text-success' : 'text-danger'}`} role="status">
          Total {total}%{total !== 100 && ` · ${total > 100 ? 'remove' : 'add'} ${Math.abs(100 - total)}%`}
        </p>
        <Button onClick={() => save.mutate(w)} disabled={total !== 100 || !changed} loading={save.isPending}>Save weights</Button>
      </div>
    </Card>
  );
}
