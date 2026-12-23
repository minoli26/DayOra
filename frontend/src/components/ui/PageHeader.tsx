import { useState, type ReactNode } from 'react';
import { CircleHelp, X, type LucideIcon } from 'lucide-react';
import { cn } from '@/lib/cn';
import { usePageMeta, type PageTone } from './pageMeta';

const TONES: Record<PageTone, { box: string; tile: string; text: string; glow: string }> = {
  main: { box: 'from-teal-500/15 via-indigo-500/10 to-indigo-500/5 border-teal-600/20', tile: 'from-teal-600 to-indigo-600', text: 'text-brand', glow: 'bg-indigo-400/20' },
  finance: { box: 'from-teal-500/20 via-emerald-500/10 to-emerald-500/5 border-teal-600/20', tile: 'from-teal-600 to-emerald-600', text: 'text-brand', glow: 'bg-emerald-400/20' },
  study: { box: 'from-indigo-500/15 via-violet-500/10 to-violet-500/5 border-indigo-600/20', tile: 'from-indigo-600 to-violet-600', text: 'text-indigo-700 dark:text-indigo-300', glow: 'bg-violet-400/20' },
  work: { box: 'from-amber-500/20 via-orange-500/10 to-orange-500/5 border-amber-600/25', tile: 'from-amber-600 to-orange-600', text: 'text-amber-800 dark:text-amber-300', glow: 'bg-orange-400/20' },
  personal: { box: 'from-rose-500/15 via-pink-500/10 to-pink-500/5 border-rose-600/20', tile: 'from-rose-600 to-pink-600', text: 'text-rose-700 dark:text-rose-300', glow: 'bg-pink-400/20' },
  account: { box: 'from-slate-500/15 via-indigo-500/10 to-slate-500/5 border-slate-500/20', tile: 'from-slate-600 to-indigo-600', text: 'text-muted', glow: 'bg-slate-400/20' },
};

export interface GuideItem {
  icon: LucideIcon;
  title: string;
  text: string;
}

const guideKey = (title: string) => `dayora-guide-${title.toLowerCase().replace(/\W+/g, '-')}`;
/** Browser storage can be blocked; the guide then simply shows again. */
const readHidden = (key: string) => {
  const phone = window.matchMedia?.('(max-width: 639px)').matches ?? false; // a phone has no room for it, the question mark stays
  try { return (localStorage.getItem(key) ?? (phone ? 'hidden' : 'shown')) === 'hidden'; } catch { return phone; }
};
const saveHidden = (key: string, hidden: boolean) => {
  try { localStorage.setItem(key, hidden ? 'hidden' : 'shown'); } catch { /* not important */ }
};

/**
 * Title of a page with the icon and colour of its menu entry. `guide` explains in three short steps what the page is for;
 * the user can hide it and open it again with the question mark.
 */
export function PageHeader({ title, description, actions, guide }: {
  title: string; description?: ReactNode; actions?: ReactNode; guide?: GuideItem[];
}) {
  const { icon: Icon, tone, area } = usePageMeta();
  const [hidden, setHidden] = useState(() => readHidden(guideKey(title)));
  const t = TONES[tone];
  const toggle = (hide: boolean) => { setHidden(hide); saveHidden(guideKey(title), hide); };
  return (
    <div className="mb-6 animate-fade-in">
      <header className={cn('relative overflow-hidden rounded-3xl border bg-gradient-to-r p-4 sm:p-6', t.box)}>
        <div className={cn('pointer-events-none absolute -right-10 -top-16 h-48 w-48 rounded-full blur-2xl', t.glow)} aria-hidden />
        <div className="relative flex flex-wrap items-center justify-between gap-4">
          {/* many or long buttons move below the title instead of pushing the page wider than the screen */}
          <div className="flex min-w-0 flex-1 basis-72 items-center gap-4">
            {Icon && (
              <span className={cn('flex h-12 w-12 shrink-0 items-center justify-center rounded-2xl bg-gradient-to-br text-white shadow-md sm:h-14 sm:w-14', t.tile)}>
                <Icon className="h-6 w-6 sm:h-7 sm:w-7" aria-hidden />
              </span>
            )}
            <div className="min-w-0">
              {area && <p className={cn('text-xs font-bold uppercase tracking-wider', t.text)}>{area}</p>}
              <div className="flex items-center gap-2">
                <h1 className="min-w-0 break-words text-2xl font-extrabold tracking-tight sm:text-3xl">{title}</h1>
                {guide && hidden && (
                  <button type="button" onClick={() => toggle(false)} aria-label="Show how this page works"
                          className="inline-flex shrink-0 items-center gap-1 rounded-full border border-border/70 bg-surface/70 px-2.5 py-1 text-xs font-semibold text-muted shadow-sm transition-colors hover:border-brand/40 hover:text-fg">
                    <CircleHelp className="h-4 w-4" aria-hidden />
                    <span className="hidden sm:inline">How it works</span>
                  </button>
                )}
              </div>
              {description && <p className="mt-1 max-w-2xl text-sm text-fg/75">{description}</p>}
            </div>
          </div>
          {actions && <div className="flex flex-wrap gap-2">{actions}</div>}
        </div>
      </header>
      {guide && !hidden && (
        <section aria-label="How this page works" className="card relative mt-3 p-4 pr-12">
          <ul className="grid gap-4 sm:grid-cols-3">
            {guide.map(({ icon: StepIcon, title: step, text }) => (
              <li key={step} className="flex items-start gap-3">
                <StepIcon className={cn('mt-0.5 h-5 w-5 shrink-0', t.text)} aria-hidden />
                <div>
                  <p className="text-sm font-semibold">{step}</p>
                  <p className="text-xs leading-relaxed text-muted">{text}</p>
                </div>
              </li>
            ))}
          </ul>
          <button type="button" onClick={() => toggle(true)} aria-label="Hide this explanation"
                  className="absolute right-2 top-2 rounded-lg p-2 text-muted hover:bg-surface-2 hover:text-fg">
            <X className="h-4 w-4" aria-hidden />
          </button>
        </section>
      )}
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
