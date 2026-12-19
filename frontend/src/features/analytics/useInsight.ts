import { useQueryClient } from '@tanstack/react-query';
import type { Insight } from '@/features/insights/api';

/** The insight a slot component is shown in. The feed that renders the slot has already loaded it. */
export function useInsight(id: string): Insight | undefined {
  return useQueryClient().getQueriesData<unknown>({ queryKey: ['insights', 'list'] })
    .flatMap(([, data]) => (Array.isArray(data) ? (data as Insight[]) : []))
    .find((i) => i.id === id);
}
