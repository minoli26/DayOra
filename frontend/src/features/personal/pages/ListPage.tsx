import { useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Check, Pencil, Plus, Trash2 } from 'lucide-react';
import { Button, Card, ConfirmDialog, EmptyState, ErrorBanner, Input, PageHeader, Spinner } from '@/components/ui';
import { cn } from '@/lib/cn';
import { personalApi, type ListItem } from '../api';
import { listIcon, listsKey } from '../lists';
import { ListModal } from '../components/ListModal';

/** One of the user's own lists: add lines, tick them off, clear the ticked ones. */
export function ListPage() {
  const { id = '' } = useParams();
  const qc = useQueryClient();
  const navigate = useNavigate();
  const list = useQuery({ queryKey: [...listsKey, id], queryFn: () => personalApi.list(id) });
  const items = useQuery({ queryKey: [...listsKey, id, 'items'], queryFn: () => personalApi.listItems(id) });
  const [text, setText] = useState('');
  const [renaming, setRenaming] = useState(false);
  const [deleting, setDeleting] = useState(false);

  // refresh this list and the counts in the sidebar / My lists
  const refresh = () => qc.invalidateQueries({ queryKey: listsKey });
  const add = useMutation({ mutationFn: () => personalApi.addListItem(id, text.trim()), onSuccess: () => { setText(''); void refresh(); } });
  const toggle = useMutation({ mutationFn: (i: ListItem) => personalApi.updateListItem(id, i.id, { done: !i.done }), onSuccess: refresh });
  const remove = useMutation({ mutationFn: (i: ListItem) => personalApi.removeListItem(id, i.id), onSuccess: refresh });
  const clear = useMutation({ mutationFn: () => personalApi.clearDoneItems(id), onSuccess: refresh });
  const del = useMutation({
    mutationFn: () => personalApi.removeList(id),
    onSuccess: async () => { await refresh(); navigate('/lists', { replace: true }); },
  });

  if (list.isLoading) return <Spinner />;
  if (list.error || !list.data) return <ErrorBanner error={list.error ?? new Error('List not found')} />;
  const Icon = listIcon(list.data.icon);
  const all = items.data ?? [];
  const done = all.filter((i) => i.done).length;

  return (
    <div>
      <PageHeader title={list.data.name}
                  description={all.length === 0 ? 'Add the first thing below.' : `${all.length - done} to do · ${done} done`}
                  actions={<>
                    <Button variant="secondary" icon={<Pencil className="h-4 w-4" />} onClick={() => setRenaming(true)}>Rename</Button>
                    <Button variant="secondary" icon={<Trash2 className="h-4 w-4" />} onClick={() => setDeleting(true)}>Delete list</Button>
                  </>} />
      <Card className="mb-4 p-5">
        <form className="flex items-end gap-3" onSubmit={(e) => { e.preventDefault(); if (text.trim()) add.mutate(); }}>
          <div className="flex-1">
            <Input label="Add to the list" value={text} maxLength={200} onChange={(e) => setText(e.target.value)} placeholder="Write something..." />
          </div>
          <Button type="submit" icon={<Plus className="h-4 w-4" />} loading={add.isPending} disabled={!text.trim()}>Add</Button>
        </form>
      </Card>
      <ErrorBanner error={items.error ?? add.error ?? toggle.error ?? remove.error ?? clear.error} />
      {items.isLoading ? <Spinner /> : all.length === 0 ? (
        <EmptyState icon={<Icon className="h-6 w-6" />} title="Nothing here yet" description="Add things one by one and tick them off when you're done." />
      ) : (
        <Card className="divide-y divide-border/70 p-0">
          {all.map((i) => (
            <div key={i.id} className="flex items-center gap-3 px-4 py-3">
              <button type="button" onClick={() => toggle.mutate(i)} aria-pressed={i.done}
                      aria-label={i.done ? `Mark ${i.text} as not done` : `Mark ${i.text} as done`}
                      className={cn('flex h-6 w-6 shrink-0 items-center justify-center rounded-md border-2 transition-colors',
                        i.done ? 'border-brand bg-brand text-brand-fg' : 'border-border hover:border-brand')}>
                {i.done && <Check className="h-4 w-4" />}
              </button>
              <span className={cn('flex-1 text-sm', i.done && 'text-muted line-through')}>{i.text}</span>
              <Button variant="ghost" size="icon" aria-label={`Remove ${i.text}`} onClick={() => remove.mutate(i)}>
                <Trash2 className="h-4 w-4" />
              </Button>
            </div>
          ))}
        </Card>
      )}
      {done > 0 && (
        <div className="mt-3">
          <Button variant="ghost" loading={clear.isPending} onClick={() => clear.mutate()}>Clear {done} done</Button>
        </div>
      )}
      <ListModal open={renaming} list={list.data} onClose={() => setRenaming(false)} />
      <ConfirmDialog open={deleting} title={`Delete "${list.data.name}"?`} message="The list and everything on it will be removed."
                     loading={del.isPending} onConfirm={() => del.mutate()} onCancel={() => setDeleting(false)} />
    </div>
  );
}
