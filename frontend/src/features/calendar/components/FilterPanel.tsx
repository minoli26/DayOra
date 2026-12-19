import { useState } from 'react';
import { Check, ChevronDown } from 'lucide-react';
import { cn } from '@/lib/cn';
import type { CalendarCategory, CalendarItem, SourceType } from '../api';
import { CATEGORY_COLORS, CATEGORY_LABELS, TYPE_LABELS, TYPES_BY_CATEGORY } from '../utils';

interface Props {
  hiddenTypes: SourceType[];
  hiddenModules: string[];
  /** Items in view (unfiltered), used to list the study modules that appear. */
  items: CalendarItem[];
  onChange: (next: { hiddenTypes: SourceType[]; hiddenModules: string[] }) => void;
}

const CATEGORIES = Object.keys(TYPES_BY_CATEGORY) as CalendarCategory[];

/**
 * Show or hide item types and study modules (E18-03). The area chips are also the colour legend of the calendar; single
 * types and modules are one click further. Choices are saved, so they stick between visits.
 */
export function FilterPanel({ hiddenTypes, hiddenModules, items, onChange }: Props) {
  const [open, setOpen] = useState(false);
  const toggleType = (t: SourceType) => onChange({
    hiddenTypes: hiddenTypes.includes(t) ? hiddenTypes.filter((x) => x !== t) : [...hiddenTypes, t],
    hiddenModules,
  });
  const toggleCategory = (c: CalendarCategory) => {
    const types = TYPES_BY_CATEGORY[c];
    const allHidden = types.every((t) => hiddenTypes.includes(t));
    onChange({
      hiddenTypes: allHidden ? hiddenTypes.filter((t) => !types.includes(t)) : [...new Set([...hiddenTypes, ...types])],
      hiddenModules,
    });
  };
  const toggleModule = (id: string) => onChange({
    hiddenTypes,
    hiddenModules: hiddenModules.includes(id) ? hiddenModules.filter((x) => x !== id) : [...hiddenModules, id],
  });

  const modules = new Map<string, { label: string; color: string }>();
  items.forEach((i) => {
    if (i.moduleId && !modules.has(i.moduleId) && i.sourceType === 'LECTURE') {
      modules.set(i.moduleId, { label: i.title.split(' ')[0], color: i.color ?? CATEGORY_COLORS.STUDY });
    }
  });
  const hidden = hiddenTypes.length + hiddenModules.length;

  return (
    <div aria-label="Calendar filters" role="group">
      <div className="flex flex-wrap items-center gap-2">
        <span className="text-sm font-medium text-muted">Show</span>
        {CATEGORIES.map((c) => {
          const on = !TYPES_BY_CATEGORY[c].every((t) => hiddenTypes.includes(t));
          return (
            <label key={c} className={cn('flex cursor-pointer select-none items-center gap-2 rounded-full border px-3 py-1.5 text-sm font-semibold transition-colors focus-within:ring-2 focus-within:ring-brand',
              on ? 'border-border bg-surface shadow-sm hover:bg-surface-2' : 'border-dashed border-border text-muted line-through hover:bg-surface')}>
              <input type="checkbox" checked={on} onChange={() => toggleCategory(c)} className="sr-only" />
              <span className="h-3 w-3 rounded-full" style={on ? { background: CATEGORY_COLORS[c] } : { boxShadow: `inset 0 0 0 2px ${CATEGORY_COLORS[c]}` }} aria-hidden />
              {CATEGORY_LABELS[c]}
            </label>
          );
        })}
        <button type="button" aria-expanded={open} onClick={() => setOpen(!open)}
          className="inline-flex items-center gap-1 rounded-full px-2 py-1.5 text-sm font-semibold text-brand hover:underline">
          {open ? 'Less' : 'More filters'}{!open && hidden > 0 && ` (${hidden} hidden)`}
          <ChevronDown className={cn('h-4 w-4 transition-transform', open && 'rotate-180')} aria-hidden />
        </button>
      </div>
      {open && (
        <div className="card mt-3 grid gap-5 p-4 sm:grid-cols-2 lg:grid-cols-4">
          {CATEGORIES.filter((c) => TYPES_BY_CATEGORY[c].length > 1).map((c) => (
            <fieldset key={c}>
              <legend className="mb-2 flex items-center gap-2 text-sm font-semibold">
                <span className="h-2.5 w-2.5 rounded-full" style={{ background: CATEGORY_COLORS[c] }} aria-hidden />{CATEGORY_LABELS[c]}
              </legend>
              {TYPES_BY_CATEGORY[c].map((t) => (
                <label key={t} className="flex cursor-pointer items-center gap-2 py-1 text-sm">
                  <input type="checkbox" className="h-4 w-4" checked={!hiddenTypes.includes(t)} onChange={() => toggleType(t)} />
                  {TYPE_LABELS[t]}
                </label>
              ))}
            </fieldset>
          ))}
          {modules.size > 0 && (
            <div className="sm:col-span-2 lg:col-span-4">
              <p className="mb-2 text-sm font-semibold">Modules</p>
              <div className="flex flex-wrap gap-2">
                {[...modules.entries()].map(([id, m]) => {
                  const on = !hiddenModules.includes(id);
                  return (
                    <button key={id} type="button" aria-pressed={on} onClick={() => toggleModule(id)}
                      className={cn('inline-flex items-center gap-1.5 rounded-full border border-border px-3 py-1 text-xs font-semibold', on ? 'bg-surface-2' : 'text-muted line-through')}>
                      {on ? <Check className="h-3 w-3" aria-hidden /> : <span className="h-2 w-2 rounded-full" style={{ background: m.color }} aria-hidden />}
                      {m.label}
                    </button>
                  );
                })}
              </div>
            </div>
          )}
        </div>
      )}
    </div>
  );
}
