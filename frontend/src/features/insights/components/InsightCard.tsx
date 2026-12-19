import { useEffect, useRef, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { AlertTriangle, ChevronDown, Info, OctagonAlert, ThumbsDown, ThumbsUp, X } from 'lucide-react';
import { slotItems } from '@/app/registry';
import { Badge, Button, Card, ErrorBanner } from '@/components/ui';
import { cn } from '@/lib/cn';
import { formatDate } from '@/lib/format';
import { invalidateFinance } from '@/lib/queryClient';
import { insightApi, type Insight } from '../api';
import { snapshotRows, typeLabel } from '../utils';

const ICONS = { INFO: Info, WARNING: AlertTriangle, CRITICAL: OctagonAlert };
const ICON_TONES = { INFO: 'bg-brand/10 text-brand', WARNING: 'bg-warning/10 text-warning', CRITICAL: 'bg-danger/10 text-danger' };
const CLOSED: Partial<Record<Insight['status'], string>> = { DISMISSED: 'Dismissed', ACTED: 'Handled' };

/** An insight with its reason, the data behind it, an action and feedback buttons (E21-07). */
export function InsightCard({ insight: i, focused = false }: { insight: Insight; focused?: boolean }) {
  const qc = useQueryClient();
  const navigate = useNavigate();
  const [open, setOpen] = useState(focused);
  const place = useRef<HTMLDivElement>(null);
  // opened from a card on the Today page: bring this insight into view
  useEffect(() => { if (focused) place.current?.scrollIntoView?.({ block: 'center' }); }, [focused]);
  const refresh = () => Promise.all([qc.invalidateQueries({ queryKey: ['insights'] }), qc.invalidateQueries({ queryKey: ['today'] })]);
  const dismiss = useMutation({ mutationFn: (v: boolean) => insightApi.dismiss(i.id, v), onSuccess: refresh });
  const feedback = useMutation({ mutationFn: (v: boolean | null) => insightApi.feedback(i.id, v), onSuccess: refresh });
  const act = useMutation({
    mutationFn: () => insightApi.act(i.id),
    onSuccess: async () => {
      await Promise.all([refresh(), invalidateFinance(), qc.invalidateQueries({ queryKey: ['safe-to-spend'] })]);
      if (!i.actionRuns && i.actionLink) navigate(i.actionLink);
    },
  });
  const Icon = ICONS[i.severity];
  const closed = i.resolved ? 'Resolved' : CLOSED[i.status];
  const extras = slotItems(`insight.${i.ruleCode}`);

  return (
    <div ref={place}>
    <Card className={cn(closed && 'opacity-70', focused && 'ring-2 ring-brand')} aria-label={i.title} role="article">
      <div className="flex items-start gap-3">
        <span className={cn('flex h-10 w-10 shrink-0 items-center justify-center rounded-xl', ICON_TONES[i.severity])}>
          <Icon className="h-5 w-5" aria-hidden />
        </span>
        <div className="min-w-0 flex-1">
          <div className="flex flex-wrap items-center gap-2">
            <h3 className="w-full text-base font-bold leading-snug">{i.title}</h3>
            <Badge>{typeLabel(i.type)}</Badge>
            {i.status === 'NEW' && !i.resolved && <Badge tone="brand">New</Badge>}
            {closed && <Badge>{closed}</Badge>}
          </div>
          <p className="mt-2 text-sm leading-relaxed">{i.message}</p>
          {extras.map(({ id, component: Extra }) => <Extra key={id} moduleId={i.id} />)}
          <button type="button" aria-expanded={open} onClick={() => setOpen(!open)} className="mt-2 flex items-center gap-1 text-sm font-medium text-brand">
            Why am I seeing this? <ChevronDown className={cn('h-4 w-4 transition-transform', open && 'rotate-180')} aria-hidden />
          </button>
          {open && (
            <div className="mt-2 rounded-xl bg-surface-2 p-3 text-sm">
              <p>{i.reason}</p>
              <dl className="mt-2 grid grid-cols-1 gap-x-6 gap-y-1 text-xs sm:grid-cols-2">
                {snapshotRows(i.snapshot).map((r) => (
                  <div key={r.label} className="flex justify-between gap-3"><dt className="text-muted">{r.label}</dt><dd className="text-right font-medium">{r.value}</dd></div>
                ))}
              </dl>
            </div>
          )}
        </div>
        {!closed && (
          <button type="button" aria-label={`Dismiss "${i.title}"`} disabled={dismiss.isPending} onClick={() => dismiss.mutate(true)}
                  className="rounded-lg p-1.5 text-muted hover:bg-surface-2"><X className="h-4 w-4" aria-hidden /></button>
        )}
      </div>
      <ErrorBanner error={act.error ?? dismiss.error ?? feedback.error} />
      <div className="mt-4 flex flex-wrap items-center gap-2 border-t border-border/70 pt-3">
        {!closed && i.actionLabel && (i.actionRuns
          ? <Button size="sm" loading={act.isPending} onClick={() => act.mutate()}>{i.actionLabel}</Button>
          : i.actionLink && <Link to={i.actionLink} className="inline-flex h-9 items-center rounded-xl bg-brand/10 px-3.5 text-sm font-semibold text-brand hover:bg-brand/20">{i.actionLabel}</Link>)}
        {i.status === 'DISMISSED' && !i.resolved && <Button size="sm" variant="secondary" loading={dismiss.isPending} onClick={() => dismiss.mutate(false)}>Bring back</Button>}
        <span className="text-xs text-muted">{formatDate(i.createdAt, { day: 'numeric', month: 'short' })}</span>
        <div className="ml-auto flex items-center gap-1" role="group" aria-label="Was this useful?">
          <span className="text-xs text-muted">Useful?</span>
          {([[true, ThumbsUp, 'Useful'], [false, ThumbsDown, 'Not useful']] as const).map(([value, ThumbIcon, label]) => (
            <button key={label} type="button" aria-label={label} aria-pressed={i.useful === value} disabled={feedback.isPending}
                    onClick={() => feedback.mutate(i.useful === value ? null : value)}
                    className={cn('rounded-lg p-2 hover:bg-surface-2', i.useful === value ? 'text-brand' : 'text-muted')}>
              <ThumbIcon className="h-4 w-4" aria-hidden />
            </button>
          ))}
        </div>
      </div>
    </Card>
    </div>
  );
}
