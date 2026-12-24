import { useState } from 'react';
import { BookOpen, CalendarPlus, GraduationCap, Plus } from 'lucide-react';
import { Button, ErrorBanner, Modal, Segmented } from '@/components/ui';
import { cn } from '@/lib/cn';
import { formatDate, formatTime } from '@/lib/format';
import { daysLeftText, type PlanItem } from '../api';
import { solidTint } from '@/lib/tint';

const LENGTHS = [30, 45, 60, 90, 120] as const;

/**
 * E24-04 the user picked a free time in the week: choose what to study and for how long, then keep it as a proposal
 * or put it straight into the calendar.
 */
export function AddBlockModal({ start, end, items, defaultMinutes, onClose, onAdd, pending, error }: {
  start: Date;
  end: Date;
  items: PlanItem[];
  defaultMinutes: number;
  onClose: () => void;
  onAdd: (item: PlanItem, minutes: number, toCalendar: boolean) => void;
  pending: boolean;
  error?: unknown;
}) {
  // only items whose deadline is after the picked time can use it
  const open = items.filter((i) => new Date(i.deadline).getTime() > start.getTime());
  const [itemId, setItemId] = useState(open[0]?.id ?? '');
  const dragged = Math.round((end.getTime() - start.getTime()) / 60_000);
  const first = dragged > 30 ? dragged : defaultMinutes;
  const [minutes, setMinutes] = useState(String(LENGTHS.reduce((a, b) => (Math.abs(b - first) < Math.abs(a - first) ? b : a))));
  const item = open.find((i) => i.id === itemId);
  const until = new Date(start.getTime() + Number(minutes) * 60_000);

  return (
    <Modal open onClose={onClose} title="Add a study block"
      description={`${formatDate(start.toISOString(), { weekday: 'long', day: 'numeric', month: 'long' })}, ${formatTime(start.toISOString())} - ${formatTime(until.toISOString())}`}
      footer={(
        <div className="flex w-full flex-wrap justify-end gap-2">
          <Button variant="secondary" icon={<Plus className="h-4 w-4" />} disabled={!item || pending} onClick={() => item && onAdd(item, Number(minutes), false)}>Add to plan</Button>
          <Button icon={<CalendarPlus className="h-4 w-4" />} disabled={!item} loading={pending} onClick={() => item && onAdd(item, Number(minutes), true)}>Add to my calendar</Button>
        </div>
      )}>
      {open.length === 0 ? (
        <p className="rounded-xl bg-surface-2 p-3 text-sm text-muted">Nothing is due after this time. Add an assignment or exam first, or pick an earlier time.</p>
      ) : (
        <div className="space-y-4">
          <fieldset>
            <legend className="mb-2 text-sm font-medium">What do you want to study?</legend>
            <ul className="max-h-64 space-y-2 overflow-y-auto pr-1">
              {open.map((i) => {
                const on = i.id === itemId;
                const Icon = i.kind === 'EXAM' ? GraduationCap : BookOpen;
                return (
                  <li key={i.id}>
                    <button type="button" aria-pressed={on} onClick={() => setItemId(i.id)}
                            className={cn('flex w-full items-center gap-3 rounded-xl border p-3 text-left transition',
                              on ? 'border-emerald-500 bg-emerald-500/10 ring-1 ring-emerald-500' : 'border-border hover:border-emerald-400')}>
                      <span className="grid h-9 w-9 shrink-0 place-items-center rounded-lg text-white" style={{ background: solidTint(i.color ?? '#10b981') }}>
                        <Icon className="h-4 w-4" aria-hidden />
                      </span>
                      <span className="min-w-0 flex-1">
                        <span className="block truncate text-sm font-semibold">{i.title}</span>
                        <span className="block text-xs text-muted">{i.moduleCode} · {i.kind === 'EXAM' ? 'exam' : 'due'} {formatDate(i.deadline, { weekday: 'short', day: 'numeric', month: 'short' })} · {daysLeftText(i.priority.daysLeft)}</span>
                      </span>
                      <span className="rounded-full bg-surface-2 px-2 py-0.5 text-xs font-bold">{Math.round(i.priority.score)}</span>
                    </button>
                  </li>
                );
              })}
            </ul>
          </fieldset>
          <div>
            <p className="mb-2 text-sm font-medium">How long?</p>
            <Segmented label="Length" value={minutes} onChange={setMinutes}
                       options={LENGTHS.map((m) => ({ value: String(m), label: m < 60 ? `${m} min` : `${m / 60} h` }))} />
          </div>
          <p className="text-xs text-muted"><strong className="text-fg">Add to plan</strong> keeps it as a proposal to review. <strong className="text-fg">Add to my calendar</strong> also creates the study session now.</p>
          <ErrorBanner error={error} />
        </div>
      )}
    </Modal>
  );
}
