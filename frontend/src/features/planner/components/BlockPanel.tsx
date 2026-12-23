import { CalendarCheck, Lock, LockOpen, Trash2 } from 'lucide-react';
import { Badge, Button, Modal } from '@/components/ui';
import { formatDate, formatTime } from '@/lib/format';
import type { PlanBlock } from '../api';

const STATUS: Record<PlanBlock['status'], { label: string; tone: 'brand' | 'success' | 'danger' }> = {
  PROPOSED: { label: 'Proposed', tone: 'brand' },
  ACCEPTED: { label: 'In your calendar', tone: 'success' },
  MISSED: { label: 'Missed', tone: 'danger' },
};

/** One block: why it is there, and accept, lock or remove it. */
export function BlockPanel({ block, onClose, onAccept, onLock, onRemove, pending }: {
  block: PlanBlock | null;
  onClose: () => void;
  onAccept: (b: PlanBlock) => void;
  onLock: (b: PlanBlock, locked: boolean) => void;
  onRemove: (b: PlanBlock) => void;
  pending: boolean;
}) {
  if (!block) return null;
  const s = STATUS[block.status];
  return (
    <Modal open onClose={onClose} title={block.title}
      description={`${formatDate(block.start, { weekday: 'long', day: 'numeric', month: 'long' })}, ${formatTime(block.start)} - ${formatTime(block.end)} (${block.minutes} min)`}
      footer={(
        <div className="flex w-full flex-wrap justify-between gap-2">
          <Button variant="ghost" icon={<Trash2 className="h-4 w-4" />} onClick={() => onRemove(block)} disabled={pending}>Remove</Button>
          <div className="flex gap-2">
            {block.status === 'ACCEPTED' && (
              <Button variant="secondary" icon={block.locked ? <LockOpen className="h-4 w-4" /> : <Lock className="h-4 w-4" />} onClick={() => onLock(block, !block.locked)} disabled={pending}>
                {block.locked ? 'Unlock' : 'Lock in place'}
              </Button>
            )}
            {block.status === 'PROPOSED' && <Button icon={<CalendarCheck className="h-4 w-4" />} onClick={() => onAccept(block)} loading={pending}>Accept</Button>}
          </div>
        </div>
      )}>
      <div className="space-y-3 text-sm">
        <div className="flex flex-wrap gap-2">
          <Badge tone={s.tone}>{s.label}</Badge>
          {block.locked && <Badge tone="warning">Locked</Badge>}
          {block.moduleCode && <Badge>{block.moduleCode}</Badge>}
          <Badge>Priority {Math.round(block.priority)}</Badge>
        </div>
        <p className="rounded-xl bg-surface-2 p-3 text-muted"><span className="font-semibold text-fg">Why here: </span>{block.reason}</p>
        <p className="text-xs text-muted">
          {block.status === 'ACCEPTED'
            ? block.locked ? 'Locked blocks stay where they are when DayOra re-plans.' : 'DayOra may move this block when your deadlines or timetable change. Lock it to keep it here.'
            : block.status === 'PROPOSED' ? 'Drag the block in the calendar to another time, or accept it as it is.'
              : 'This study time was not logged. Its work is planned again.'}
        </p>
      </div>
    </Modal>
  );
}
