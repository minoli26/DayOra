import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Check, Plus, Star, X } from 'lucide-react';
import { CategoryIcon } from '@/components/ui';
import { formatLKR } from '@/lib/format';
import { invalidateFinance } from '@/lib/queryClient';
import { cn } from '@/lib/cn';
import { txApi, type Favourite } from '../api';
import { useFavourites } from '../hooks';

/**
 * One-tap favourite expenses (E02-08): tapping "Tea - Rs. 80" records it immediately with the current time.
 * Frequent expenses are suggested as new favourites.
 */
export function QuickAdd({ editable = false }: { editable?: boolean }) {
  const qc = useQueryClient();
  const { data: favourites = [] } = useFavourites();
  const { data: suggestions = [] } = useQuery({ queryKey: ['favourites', 'suggestions'], queryFn: txApi.suggestions });
  const [justAdded, setJustAdded] = useState<string | null>(null);

  const use = useMutation({
    mutationFn: (f: Favourite) => txApi.useFavourite(f.id),
    onSuccess: async (_tx, f) => {
      setJustAdded(f.id);
      window.setTimeout(() => setJustAdded(null), 1500);
      await invalidateFinance();
    },
  });
  const save = useMutation({
    mutationFn: txApi.createFavourite,
    onSuccess: () => qc.invalidateQueries({ queryKey: ['favourites'] }),
  });
  const remove = useMutation({
    mutationFn: txApi.deleteFavourite,
    onSuccess: () => qc.invalidateQueries({ queryKey: ['favourites'] }),
  });

  if (favourites.length === 0 && suggestions.length === 0) {
    return <p className="text-sm text-muted">Tip: star an expense in your history to add it here for one-tap entry.</p>;
  }

  return (
    <div className="flex flex-col gap-3">
      {favourites.length > 0 && (
        <div className="flex flex-wrap gap-2" aria-label="Quick add favourites">
          {favourites.map((f) => (
            <span key={f.id} className="group relative">
              <button
                type="button"
                onClick={() => use.mutate(f)}
                disabled={use.isPending}
                className={cn(
                  'flex items-center gap-2 rounded-full border px-3 py-1.5 text-sm transition-colors',
                  justAdded === f.id ? 'border-success bg-success/10 text-success' : 'border-border bg-surface hover:border-brand hover:bg-brand/5',
                )}
                aria-label={`Add ${f.label} ${formatLKR(f.amount)}`}
              >
                {justAdded === f.id ? <Check className="h-4 w-4" /> : <CategoryIcon name={f.categoryIcon} color={f.categoryColor} size="sm" />}
                <span className="font-medium">{f.label}</span>
                <span className="text-muted">{formatLKR(f.amount)}</span>
              </button>
              {editable && (
                <button type="button" onClick={() => remove.mutate(f.id)} aria-label={`Remove favourite ${f.label}`}
                        className="absolute -right-1 -top-1 flex h-6 w-6 items-center justify-center rounded-full bg-danger text-white dark:text-slate-950 focus-visible:opacity-100 [@media(hover:hover)]:opacity-0 [@media(hover:hover)]:group-hover:opacity-100 [@media(hover:hover)]:focus-visible:opacity-100">
                  <X className="h-3 w-3" />
                </button>
              )}
            </span>
          ))}
        </div>
      )}
      {suggestions.length > 0 && (
        <div className="flex flex-wrap items-center gap-2 text-sm">
          <span className="flex items-center gap-1 text-muted"><Star className="h-3.5 w-3.5" /> You often add:</span>
          {suggestions.slice(0, 3).map((s) => (
            <button key={`${s.categoryId}-${s.amount}-${s.label}`} type="button"
                    onClick={() => save.mutate({ label: s.label, amount: s.amount, categoryId: s.categoryId, note: s.label })}
                    className="flex items-center gap-1 rounded-full border border-dashed border-border px-2.5 py-1 hover:border-brand hover:text-brand">
              <Plus className="h-3.5 w-3.5" /> {s.label} {formatLKR(s.amount)}
            </button>
          ))}
        </div>
      )}
    </div>
  );
}
