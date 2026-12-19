import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Flag, Pin, PinOff } from 'lucide-react';
import { Badge, Button, Card, CardHeader, ErrorBanner, Modal, Spinner } from '@/components/ui';
import { cn } from '@/lib/cn';
import { todayApi, type Priority } from '../api';
import { useToday } from '../hooks';

function usePin() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, pinned }: { id: string; pinned: boolean }) => todayApi.pin(id, pinned),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['today'] }),
  });
}

/** The three tasks that matter most, from deadline and priority; the user can pin their own (E20-03). */
export function PrioritiesWidget() {
  const { data } = useToday();
  const pin = usePin();
  const [choosing, setChoosing] = useState(false);
  const top = data?.priorities ?? [];
  return (
    <Card>
      <CardHeader title="Top priorities" icon={<Flag className="h-5 w-5" />}
                  action={<Button size="sm" variant="ghost" onClick={() => setChoosing(true)}>Choose</Button>} />
      <ErrorBanner error={pin.error} />
      {data && top.length === 0 ? <p className="text-sm text-muted">No open tasks. Enjoy the free time.</p> : (
        <ol className="flex flex-col gap-3">
          {top.map((p, i) => (
            <li key={p.item.id} className="flex items-center gap-3">
              <span className="flex h-7 w-7 shrink-0 items-center justify-center rounded-full bg-brand/10 text-sm font-bold text-brand" aria-hidden>{i + 1}</span>
              <div className="min-w-0 flex-1">
                <Link to={p.item.link} className="block truncate text-sm font-medium hover:underline">{p.item.title}</Link>
                <p className={cn('truncate text-xs', p.overdue ? 'text-danger' : 'text-muted')}>{p.reason}</p>
              </div>
              <PinButton p={p} pending={pin.isPending} onClick={() => pin.mutate({ id: p.item.id, pinned: !p.pinned })} />
            </li>
          ))}
        </ol>
      )}
      {choosing && <ChooseModal onClose={() => setChoosing(false)} />}
    </Card>
  );
}

function PinButton({ p, pending, onClick }: { p: Priority; pending: boolean; onClick: () => void }) {
  const Icon = p.pinned ? PinOff : Pin;
  return (
    <button type="button" disabled={pending} onClick={onClick} aria-label={p.pinned ? `Unpin "${p.item.title}"` : `Pin "${p.item.title}"`}
            className={cn('shrink-0 rounded-lg p-2 hover:bg-surface-2', p.pinned ? 'text-brand' : 'text-muted')}>
      <Icon className="h-4 w-4" aria-hidden />
    </button>
  );
}

function ChooseModal({ onClose }: { onClose: () => void }) {
  const { data, error } = useQuery({ queryKey: ['today', 'candidates'], queryFn: todayApi.candidates });
  const pin = usePin();
  return (
    <Modal open onClose={onClose} title="Choose your priorities" description="Pin up to three tasks. They stay on top until they are done."
           footer={<Button onClick={onClose}>Done</Button>}>
      <ErrorBanner error={error ?? pin.error} />
      {!data && !error && <Spinner />}
      {data?.length === 0 && <p className="text-sm text-muted">You have no open tasks.</p>}
      <ul className="flex flex-col divide-y divide-border">
        {data?.map((p) => (
          <li key={p.item.id} className="flex items-center gap-3 py-2">
            <div className="min-w-0 flex-1">
              <p className="truncate text-sm font-medium">{p.item.title}</p>
              <p className="truncate text-xs text-muted">{p.reason}</p>
            </div>
            {p.pinned && <Badge tone="brand">Pinned</Badge>}
            <PinButton p={p} pending={pin.isPending} onClick={() => pin.mutate({ id: p.item.id, pinned: !p.pinned })} />
          </li>
        ))}
      </ul>
    </Modal>
  );
}
