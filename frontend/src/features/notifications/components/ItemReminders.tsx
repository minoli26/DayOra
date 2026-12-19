import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { BellRing } from 'lucide-react';
import type { SlotProps } from '@/app/registry';
import { notificationApi } from '../api';
import { REMINDER_OFFSETS } from '../utils';

/** Reminder choices inside the details of any calendar item: task, event, deadline, lecture or bill (E19-01). */
export function ItemReminders({ moduleId: itemId }: SlotProps) {
  const qc = useQueryClient();
  const { data: reminders, isLoading } = useQuery({
    queryKey: ['reminders', itemId], queryFn: () => notificationApi.reminders(itemId),
  });
  const save = useMutation({
    mutationFn: (offsets: number[]) => notificationApi.saveReminders(itemId, offsets),
    onSuccess: (list) => qc.setQueryData(['reminders', itemId], list),
  });
  const chosen = (reminders ?? []).map((r) => r.offsetMinutes);
  const toggle = (m: number) => save.mutate(chosen.includes(m) ? chosen.filter((x) => x !== m) : [...chosen, m]);

  return (
    <fieldset className="border-t border-border pt-3" disabled={isLoading || save.isPending}>
      <legend className="sr-only">Reminders</legend>
      <p className="mb-2 flex items-center gap-2 text-sm font-semibold"><BellRing className="h-4 w-4 text-brand" aria-hidden />Remind me</p>
      <div className="flex flex-wrap gap-1.5">
        {REMINDER_OFFSETS.map((o) => (
          <button key={o.minutes} type="button" aria-pressed={chosen.includes(o.minutes)} onClick={() => toggle(o.minutes)}
            className={`rounded-lg px-2.5 py-1 text-xs font-semibold ${chosen.includes(o.minutes) ? 'gradient-brand text-brand-fg' : 'bg-surface-2 text-muted hover:text-fg'}`}>
            {o.label}
          </button>
        ))}
      </div>
      {save.error && <p role="alert" className="mt-2 text-xs text-danger">{save.error.message}</p>}
    </fieldset>
  );
}
