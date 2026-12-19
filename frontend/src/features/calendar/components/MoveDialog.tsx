import { useState } from 'react';
import { AlertTriangle, Lock } from 'lucide-react';
import { Button, ErrorBanner, Modal, Segmented } from '@/components/ui';
import type { CalendarItem, CheckResult, MoveScope, TimeSlot } from '../api';
import { seriesOnly, slotLabel } from '../utils';

export interface PendingMove {
  item: CalendarItem;
  start: string;
  end: string;
  check: CheckResult | null;
}

interface Props {
  move: PendingMove;
  saving: boolean;
  error: unknown;
  onConfirm: (choice: { start: string; end: string; scope: MoveScope; confirmFixed: boolean }) => void;
  onCancel: () => void;
}

/**
 * Asks how to apply a drag-and-drop (E18-04): this occurrence or the whole series, confirms moving a fixed
 * commitment, and warns about clashes with up to three free alternatives (E18-06).
 */
export function MoveDialog({ move, saving, error, onConfirm, onCancel }: Props) {
  const { item, check } = move;
  const locked = seriesOnly(item.sourceType);
  const [scope, setScope] = useState<MoveScope>(locked ? 'ALL' : 'THIS');
  const [slot, setSlot] = useState<TimeSlot>({ start: move.start, end: move.end });
  const conflicts = slot.start === move.start ? check?.conflicts ?? [] : [];

  return (
    <Modal
      open
      onClose={onCancel}
      title={`Move "${item.title}"?`}
      description={slotLabel(slot.start, slot.end)}
      footer={(
        <>
          <Button variant="secondary" onClick={onCancel}>Cancel</Button>
          <Button loading={saving} variant={conflicts.length ? 'danger' : 'primary'}
            onClick={() => onConfirm({ ...slot, scope, confirmFixed: item.fixed })}>
            {conflicts.length ? 'Move anyway' : 'Move'}
          </Button>
        </>
      )}
    >
      <div className="space-y-4">
        {Boolean(error) && <ErrorBanner error={error} />}
        {item.fixed && (
          <p className="flex items-start gap-2 rounded-xl bg-warning/10 p-3 text-sm">
            <Lock className="mt-0.5 h-4 w-4 shrink-0 text-warning" aria-hidden />
            This is a fixed commitment. Only move it if the real time has changed.
          </p>
        )}
        {item.recurring && (
          <div className="space-y-1">
            <p className="text-sm font-medium">This item repeats</p>
            {locked ? (
              <p className="text-xs text-muted">Lectures and shifts follow a weekly pattern, so every week moves.</p>
            ) : (
              <Segmented label="Apply to" value={scope} onChange={setScope}
                options={[{ value: 'THIS', label: 'This event' }, { value: 'ALL', label: 'All events' }]} />
            )}
          </div>
        )}
        {conflicts.length > 0 && (
          <div className="space-y-2 rounded-xl border border-danger/30 bg-danger/5 p-3" role="alert">
            <p className="flex items-center gap-2 text-sm font-semibold text-danger">
              <AlertTriangle className="h-4 w-4" aria-hidden /> Clashes with
            </p>
            <ul className="list-inside list-disc text-sm">
              {conflicts.map((c) => <li key={c.id}>{c.title} ({slotLabel(c.start, c.end)})</li>)}
            </ul>
          </div>
        )}
        {(check?.alternatives.length ?? 0) > 0 && (
          <div className="space-y-2">
            <p className="text-sm font-medium">Free times nearby</p>
            <div className="flex flex-wrap gap-2">
              {check!.alternatives.map((a) => (
                <Button key={a.start} size="sm" variant={slot.start === a.start ? 'primary' : 'secondary'}
                  onClick={() => setSlot(a)}>
                  {slotLabel(a.start, a.end)}
                </Button>
              ))}
            </div>
          </div>
        )}
      </div>
    </Modal>
  );
}
