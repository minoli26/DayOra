import { Select } from '@/components/ui';
import type { Category } from '../api';
import { selectableCategories } from '../utils';

/** Category picker with optgroups; only leaf categories can be chosen. */
export function CategorySelect({ tree, value, onChange, error, label = 'Category', allowAll }: {
  tree: Category[];
  value: string;
  onChange: (id: string) => void;
  error?: string;
  label?: string;
  /** Filters: allow picking a top-level category (includes its sub-categories). */
  allowAll?: boolean;
}) {
  return (
    <Select label={label} value={value} onChange={(e) => onChange(e.target.value)} error={error}>
      <option value="">{allowAll ? 'All categories' : 'Choose a category'}</option>
      {allowAll
        ? tree.map((p) => (
            <optgroup key={p.id} label={p.name}>
              <option value={p.id}>{p.name} (all)</option>
              {p.children.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
            </optgroup>
          ))
        : selectableCategories(tree).map((g) => (
            <optgroup key={g.group} label={g.group}>
              {g.options.map((o) => <option key={o.id} value={o.id}>{o.label}</option>)}
            </optgroup>
          ))}
    </Select>
  );
}
