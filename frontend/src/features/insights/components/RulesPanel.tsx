import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { SlidersHorizontal } from 'lucide-react';
import { Card, CardHeader, ErrorBanner, Spinner, Toggle } from '@/components/ui';
import { insightApi, type InsightRule } from '../api';
import { typeLabel } from '../utils';

const liked = (r: InsightRule) => (r.usefulness > 1 ? ' Shown higher, because you found it useful.' : r.usefulness < 1 ? ' Shown lower, because you found it less useful.' : '');

/** Every rule of the engine with an on/off switch. */
export function RulesPanel() {
  const qc = useQueryClient();
  const { data, error, isLoading } = useQuery({ queryKey: ['insights', 'rules'], queryFn: insightApi.rules });
  const set = useMutation({
    mutationFn: ({ code, enabled }: { code: string; enabled: boolean }) => insightApi.setRule(code, enabled),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['insights'] }),
  });
  if (isLoading) return <Spinner />;
  const types = [...new Set((data ?? []).map((r) => r.type))];
  return (
    <div className="flex flex-col gap-5">
      <p className="text-sm text-muted">Choose what DayOra may tell you about. Switch off anything you do not need.</p>
      <ErrorBanner error={error ?? set.error} />
      {types.map((type) => (
        <Card key={type}>
          <CardHeader title={typeLabel(type)} icon={<SlidersHorizontal className="h-5 w-5" />} />
          <div className="flex flex-col gap-4">
            {data?.filter((r) => r.type === type).map((r) => (
              <Toggle key={r.code} label={r.name} description={r.description + liked(r)} checked={r.enabled}
                      onChange={(enabled) => set.mutate({ code: r.code, enabled })} />
            ))}
          </div>
        </Card>
      ))}
    </div>
  );
}
