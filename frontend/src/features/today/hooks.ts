import { useEffect, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { todayApi } from './api';

/** All Today widgets share this one request. Always fresh when the page opens. */
export function useToday() {
  return useQuery({ queryKey: ['today'], queryFn: todayApi.get, staleTime: 0 });
}

/** The current time, refreshed every half minute, so the running item stays highlighted. */
export function useNow(everyMs = 30_000) {
  const [now, setNow] = useState(() => Date.now());
  useEffect(() => {
    const id = window.setInterval(() => setNow(Date.now()), everyMs);
    return () => window.clearInterval(id);
  }, [everyMs]);
  return now;
}

/** Ticks an item off and refreshes every list it can appear in. */
export function useComplete() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ itemId, done }: { itemId: string; done: boolean; title: string }) => todayApi.complete(itemId, done),
    onSuccess: () =>
      Promise.all(['today', 'calendar', 'work', 'personal', 'assessments', 'study-sessions']
        .map((k) => qc.invalidateQueries({ queryKey: [k] }))),
  });
}
