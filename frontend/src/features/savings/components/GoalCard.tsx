import { History, ImagePlus, Minus, Pencil, Plus, Target } from 'lucide-react';
import { Badge, Button, Card, ProgressBar } from '@/components/ui';
import { formatDate, formatLKR, formatPercent } from '@/lib/format';
import { STATUS_LABEL, STATUS_TONE, type Goal } from '../api';

export function GoalCard({ goal: g, onContribute, onWithdraw, onHistory, onEdit, onImage }: {
  goal: Goal;
  onContribute?: () => void;
  onWithdraw?: () => void;
  onHistory?: () => void;
  onEdit?: () => void;
  onImage?: () => void;
}) {
  return (
    <Card className="flex flex-col gap-3 overflow-hidden">
      {g.imageUrl && <img src={g.imageUrl} alt="" className="-mx-5 -mt-5 h-32 w-[calc(100%+2.5rem)] max-w-none object-cover" />}
      <div className="flex items-start gap-3">
        {!g.imageUrl && <span className="flex h-10 w-10 items-center justify-center rounded-xl bg-brand/10 text-brand"><Target className="h-5 w-5" /></span>}
        <div className="min-w-0 flex-1">
          <p className="truncate font-semibold">{g.name}</p>
          <p className="text-xs text-muted">By {formatDate(g.deadline)}</p>
        </div>
        <Badge tone={STATUS_TONE[g.status]}>{STATUS_LABEL[g.status]}</Badge>
      </div>
      <div>
        <div className="mb-1 flex justify-between text-sm">
          <span><span className="font-semibold">{formatLKR(g.saved, { whole: true })}</span> <span className="text-muted">of {formatLKR(g.targetAmount, { whole: true })}</span></span>
          <span className="text-muted">{formatPercent(g.percent)}</span>
        </div>
        <ProgressBar value={g.percent} tone={g.status === 'ACHIEVED' ? 'success' : g.status === 'BEHIND' ? 'warning' : 'brand'} label={`${g.name} progress`} />
      </div>
      {g.status !== 'ACHIEVED' && (
        <p className="text-sm text-muted">
          Save <span className="font-medium text-fg">{formatLKR(g.requiredPerMonth, { whole: true })}</span> per month
          {g.monthsLeft > 0 ? ` for ${g.monthsLeft} month${g.monthsLeft === 1 ? '' : 's'}` : ' - the deadline has passed'}.
          {g.status === 'BEHIND' && g.monthsLeft > 0 && <> You should have about {formatLKR(g.expectedByNow, { whole: true })} by now.</>}
        </p>
      )}
      {(onContribute || onWithdraw) && (
        <div className="mt-auto flex flex-wrap gap-2 pt-1">
          {onContribute && <Button size="sm" icon={<Plus className="h-4 w-4" />} onClick={onContribute}>Add money</Button>}
          {onWithdraw && <Button size="sm" variant="secondary" icon={<Minus className="h-4 w-4" />} onClick={onWithdraw} disabled={g.saved <= 0}>Withdraw</Button>}
          <span className="flex-1" />
          {onHistory && <Button size="icon" variant="ghost" aria-label="History" onClick={onHistory}><History className="h-4 w-4" /></Button>}
          {onImage && <Button size="icon" variant="ghost" aria-label="Add picture" onClick={onImage}><ImagePlus className="h-4 w-4" /></Button>}
          {onEdit && <Button size="icon" variant="ghost" aria-label="Edit goal" onClick={onEdit}><Pencil className="h-4 w-4" /></Button>}
        </div>
      )}
    </Card>
  );
}
