import { Pencil, RotateCcw, Trash2 } from 'lucide-react';
import { Badge, Button, Card, CategoryIcon, ProgressBar } from '@/components/ui';
import { formatDate, formatLKR, formatPercent } from '@/lib/format';
import type { Budget } from '../api';
import { budgetTone, daysLeft } from '../utils';

/** Spent, remaining, % used and colour by status (E03-02); alerts already sent this period (E03-03). */
export function BudgetCard({ budget: b, onEdit, onDelete, compact }: {
  budget: Budget;
  onEdit?: () => void;
  onDelete?: () => void;
  compact?: boolean;
}) {
  const tone = budgetTone(b.percentUsed);
  const perDay = b.remaining > 0 ? b.remaining / daysLeft(b.periodEnd) : 0;
  return (
    <Card className={b.active ? '' : 'opacity-60'}>
      <div className="flex items-center gap-3">
        <CategoryIcon name={b.categoryIcon} color={b.categoryColor} />
        <div className="min-w-0 flex-1">
          <p className="truncate font-medium">{b.categoryName}</p>
          <p className="text-xs text-muted">
            {b.period === 'WEEKLY' ? 'Weekly' : 'Monthly'} - {formatDate(b.periodStart, { day: 'numeric', month: 'short' })} to{' '}
            {formatDate(b.periodEnd, { day: 'numeric', month: 'short' })}
          </p>
        </div>
        <Badge tone={tone}>{formatPercent(b.percentUsed)}</Badge>
      </div>
      <div className="mt-3">
        <ProgressBar value={b.percentUsed} label={`${b.categoryName} budget used`} />
      </div>
      <div className="mt-2 flex items-baseline justify-between text-sm">
        <span>
          <span className="font-semibold">{formatLKR(b.spent, { whole: true })}</span>
          <span className="text-muted"> of {formatLKR(b.available, { whole: true })}</span>
        </span>
        <span className={b.remaining < 0 ? 'font-medium text-danger' : 'text-muted'}>
          {b.remaining < 0 ? `${formatLKR(-b.remaining, { whole: true })} over` : `${formatLKR(b.remaining, { whole: true })} left`}
        </span>
      </div>
      {!compact && (
        <>
          <div className="mt-2 flex flex-wrap gap-2 text-xs text-muted">
            {b.remaining > 0 && <span>About {formatLKR(perDay, { whole: true })} per day for the rest of the period</span>}
            {b.carriedOver > 0 && <Badge tone="success"><RotateCcw className="h-3 w-3" />{formatLKR(b.carriedOver, { whole: true })} rolled over</Badge>}
            {b.alertsSent.length > 0 && <span>Alerts sent: {b.alertsSent.map((t) => `${t}%`).join(', ')}</span>}
          </div>
          {(onEdit || onDelete) && (
            <div className="mt-3 flex justify-end gap-1">
              {onEdit && <Button variant="ghost" size="sm" icon={<Pencil className="h-4 w-4" />} onClick={onEdit}>Edit</Button>}
              {onDelete && <Button variant="ghost" size="sm" icon={<Trash2 className="h-4 w-4" />} onClick={onDelete}>Delete</Button>}
            </div>
          )}
        </>
      )}
    </Card>
  );
}
