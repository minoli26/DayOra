import { useState, type FormEvent } from 'react';
import { SlidersHorizontal } from 'lucide-react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Button, Card, CardHeader, ErrorBanner, Input, Spinner, Toggle } from '@/components/ui';
import { formatLKR } from '@/lib/format';
import { cashFlowApi, type CashFlowSettings } from '../api';

/** Buffer, goals in or out of the reservation (E22-03) and the smoothing factor of the forecast (E22-04). */
export function SettingsForm() {
  const { data, error } = useQuery({ queryKey: ['safe-to-spend', 'settings'], queryFn: cashFlowApi.settings });
  if (error) return <ErrorBanner error={error} />;
  if (!data) return <Spinner />;
  return <Form initial={data} />;
}

function Form({ initial }: { initial: CashFlowSettings }) {
  const qc = useQueryClient();
  const [buffer, setBuffer] = useState(String(initial.buffer));
  const [factor, setFactor] = useState(String(initial.smoothingFactor));
  const [excluded, setExcluded] = useState(() => initial.goals.filter((g) => !g.reserved).map((g) => g.id));
  const save = useMutation({
    mutationFn: () => cashFlowApi.save({ buffer: Number(buffer), smoothingFactor: Number(factor), excludedGoals: excluded }),
    onSuccess: () => Promise.all(['safe-to-spend', 'today'].map((k) => qc.invalidateQueries({ queryKey: [k] }))),
  });
  const submit = (e: FormEvent) => { e.preventDefault(); save.mutate(); };
  return (
    <Card>
      <CardHeader title="Your plan" subtitle="Decide what must not be spent" icon={<SlidersHorizontal className="h-5 w-5" />} />
      <form onSubmit={submit} className="flex flex-col gap-4">
        <Input label="Safety buffer (Rs.)" hint="A little money you always keep, for surprises" type="number" min="0" step="any" required value={buffer} onChange={(e) => setBuffer(e.target.value)} />
        {initial.goals.length > 0 && (
          <fieldset className="flex flex-col gap-3">
            <legend className="mb-2 text-sm font-medium">Keep these savings aside</legend>
            {initial.goals.map((g) => (
              <Toggle key={g.id} label={g.name} description={`${formatLKR(g.saved)} saved`} checked={!excluded.includes(g.id)}
                      onChange={(on) => setExcluded((x) => (on ? x.filter((id) => id !== g.id) : [...x, g.id]))} />
            ))}
          </fieldset>
        )}
        <details className="rounded-xl border border-border/70 px-4 py-3">
          <summary className="cursor-pointer text-sm font-medium">Advanced: how the forecast learns</summary>
          <div className="mt-3">
            <label className="label" htmlFor="forecast-speed">Follow my latest days</label>
            <input id="forecast-speed" type="range" min="0.05" max="0.95" step="0.05" value={factor} onChange={(e) => setFactor(e.target.value)}
                   className="w-full accent-brand" />
            <div className="flex justify-between text-xs text-muted"><span>Slowly, steadier</span><span>{factor}</span><span>Quickly</span></div>
          </div>
        </details>
        <ErrorBanner error={save.error} />
        <div className="flex items-center gap-3">
          <Button type="submit" loading={save.isPending}>Save</Button>
          {save.isSuccess && <span role="status" className="text-sm text-success">Saved</span>}
        </div>
      </form>
    </Card>
  );
}
