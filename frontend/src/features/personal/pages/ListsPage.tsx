import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { ListPlus, Plus } from 'lucide-react';
import { Button, EmptyState, ErrorBanner, PageHeader, Spinner } from '@/components/ui';
import { personalApi } from '../api';
import { listIcon, listsKey } from '../lists';
import { ListModal } from '../components/ListModal';

const IDEAS = ['Books to read', 'Films to watch', 'Packing list', 'Gift ideas', 'Places to visit', 'Recipes to try'];

/** All the user's own lists; each one also appears in the sidebar under Personal. */
export function ListsPage() {
  const lists = useQuery({ queryKey: listsKey, queryFn: personalApi.lists });
  const [creating, setCreating] = useState(false);
  return (
    <div>
      <PageHeader title="My lists" description="Make a list for anything else you want to keep track of. Each list gets its own place in the menu."
                  actions={<Button icon={<Plus className="h-4 w-4" />} onClick={() => setCreating(true)}>New list</Button>} />
      <ErrorBanner error={lists.error} />
      {lists.isLoading ? <Spinner /> : (lists.data ?? []).length === 0 ? (
        <EmptyState icon={<ListPlus className="h-6 w-6" />} title="No lists yet"
                    description={`Ideas: ${IDEAS.join(', ')}.`}
                    action={<Button icon={<Plus className="h-4 w-4" />} onClick={() => setCreating(true)}>New list</Button>} />
      ) : (
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {lists.data!.map((l) => {
            const Icon = listIcon(l.icon);
            return (
              <Link key={l.id} to={`/lists/${l.id}`} className="card card-hover flex items-center gap-4 p-5">
                <span className="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl bg-rose-500/15 text-rose-600 dark:text-rose-300">
                  <Icon className="h-5 w-5" aria-hidden />
                </span>
                <span className="min-w-0">
                  <span className="block truncate font-semibold">{l.name}</span>
                  <span className="block text-sm text-muted">
                    {l.itemCount === 0 ? 'Empty' : `${l.openCount} to do · ${l.itemCount - l.openCount} done`}
                  </span>
                </span>
              </Link>
            );
          })}
        </div>
      )}
      <ListModal open={creating} onClose={() => setCreating(false)} />
    </div>
  );
}
