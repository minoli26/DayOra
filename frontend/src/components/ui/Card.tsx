import type { HTMLAttributes, ReactNode } from 'react';
import { cn } from '@/lib/cn';

export function Card({ className, ...rest }: HTMLAttributes<HTMLDivElement>) {
  // An own padding replaces the default one; both together would be decided by the order in the style sheet
  const ownPadding = /(^|\s)p-\d/.test(className ?? '');
  return <div className={cn('card', !ownPadding && 'p-4 sm:p-5', className)} {...rest} />;
}

export function CardHeader({ title, subtitle, action, icon }: {
  title: ReactNode;
  subtitle?: ReactNode;
  action?: ReactNode;
  icon?: ReactNode;
}) {
  return (
    <div className="mb-4 flex items-start justify-between gap-3">
      <div className="flex min-w-0 items-center gap-3">
        {icon && <span className="icon-chip">{icon}</span>}
        <div className="min-w-0">
          <h2 className="truncate text-[15px] font-semibold tracking-tight">{title}</h2>
          {subtitle && <p className="text-sm text-muted">{subtitle}</p>}
        </div>
      </div>
      {action}
    </div>
  );
}

const tones = {
  default: { text: 'text-fg', chip: 'bg-brand/10 text-brand' },
  success: { text: 'text-success', chip: 'bg-success/10 text-success' },
  warning: { text: 'text-warning', chip: 'bg-warning/10 text-warning' },
  danger: { text: 'text-danger', chip: 'bg-danger/10 text-danger' },
};

/** Small KPI tile: label, big value, optional hint. */
export function StatCard({ label, value, hint, tone = 'default', icon }: {
  label: string;
  value: ReactNode;
  hint?: ReactNode;
  tone?: 'default' | 'success' | 'warning' | 'danger';
  icon?: ReactNode;
}) {
  return (
    <Card className="card-hover flex flex-col gap-1.5">
      <div className="flex items-center justify-between text-sm font-medium text-muted">
        <span>{label}</span>
        {icon && <span className={cn('inline-flex h-8 w-8 items-center justify-center rounded-lg', tones[tone].chip)}>{icon}</span>}
      </div>
      <div className={cn('text-2xl font-bold tracking-tight', tones[tone].text)}>{value}</div>
      {hint && <div className="text-xs text-muted">{hint}</div>}
    </Card>
  );
}
