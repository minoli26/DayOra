import type { ReactNode } from 'react';

export function PageHeader({ title, description, actions }: { title: string; description?: ReactNode; actions?: ReactNode }) {
  return (
    <div className="mb-6 flex animate-fade-in flex-wrap items-end justify-between gap-4">
      {/* many or long buttons move below the title instead of pushing the page wider than the screen */}
      <div className="min-w-0 flex-1 basis-72">
        <h1 className="text-2xl font-bold tracking-tight sm:text-[28px]">{title}</h1>
        {description && <p className="mt-1 max-w-2xl text-sm text-muted">{description}</p>}
      </div>
      {actions && <div className="flex flex-wrap gap-2">{actions}</div>}
    </div>
  );
}

export function Tabs<T extends string>({ value, onChange, tabs }: {
  value: T;
  onChange: (value: T) => void;
  tabs: { value: T; label: ReactNode; count?: number }[];
}) {
  return (
    <div role="tablist" className="mb-5 inline-flex max-w-full gap-1 overflow-x-auto rounded-2xl border border-border/70 bg-surface p-1 shadow-sm">
      {tabs.map((t) => (
        <button
          key={t.value}
          role="tab"
          type="button"
          aria-selected={value === t.value}
          onClick={() => onChange(t.value)}
          className={
            'whitespace-nowrap rounded-xl px-4 py-2 text-sm font-semibold transition-all ' +
            (value === t.value ? 'gradient-brand text-brand-fg shadow-sm' : 'text-muted hover:bg-surface-2 hover:text-fg')
          }
        >
          {t.label}
          {t.count !== undefined && <span className="ml-1.5 rounded-full bg-black/10 px-1.5 text-xs">{t.count}</span>}
        </button>
      ))}
    </div>
  );
}
