import type { CalendarCategory, CalendarItem, SourceType } from '../api';
import { CATEGORY_COLORS, CATEGORY_LABELS, TYPE_LABELS, TYPES_BY_CATEGORY } from '../utils';

interface Props {
  hiddenTypes: SourceType[];
  hiddenModules: string[];
  /** Items in view (unfiltered), used to list the study modules that appear. */
  items: CalendarItem[];
  onChange: (next: { hiddenTypes: SourceType[]; hiddenModules: string[] }) => void;
}

/** Show or hide item types and study modules (E18-03). Choices are saved, so they stick between visits. */
export function FilterPanel({ hiddenTypes, hiddenModules, items, onChange }: Props) {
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

  return (
    <div className="space-y-4" aria-label="Calendar filters">
      {(Object.keys(TYPES_BY_CATEGORY) as CalendarCategory[]).map((c) => {
        const types = TYPES_BY_CATEGORY[c];
        const allHidden = types.every((t) => hiddenTypes.includes(t));
        return (
          <div key={c}>
            <label className="flex cursor-pointer items-center gap-2 text-sm font-semibold">
              <input type="checkbox" checked={!allHidden} onChange={() => toggleCategory(c)} className="accent-current"
                style={{ color: CATEGORY_COLORS[c] }} />
              <span className="h-2.5 w-2.5 rounded-full" style={{ background: CATEGORY_COLORS[c] }} aria-hidden />
              {CATEGORY_LABELS[c]}
            </label>
            {types.length > 1 && (
              <div className="ml-6 mt-1 space-y-1">
                {types.map((t) => (
                  <label key={t} className="flex cursor-pointer items-center gap-2 text-xs text-muted">
                    <input type="checkbox" checked={!hiddenTypes.includes(t)} onChange={() => toggleType(t)} />
                    {TYPE_LABELS[t]}
                  </label>
                ))}
              </div>
            )}
          </div>
        );
      })}
      {modules.size > 0 && (
        <div>
          <p className="text-sm font-semibold">Modules</p>
          <div className="mt-1 flex flex-wrap gap-1.5">
            {[...modules.entries()].map(([id, m]) => (
              <button key={id} type="button" aria-pressed={!hiddenModules.includes(id)} onClick={() => toggleModule(id)}
                className="rounded-full border px-2.5 py-0.5 text-xs font-semibold transition-opacity"
                style={{ borderColor: m.color, color: m.color, opacity: hiddenModules.includes(id) ? 0.4 : 1 }}>
                {m.label}
              </button>
            ))}
          </div>
        </div>
      )}
    </div>
  );
}
