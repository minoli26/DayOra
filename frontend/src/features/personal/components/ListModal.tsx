import { useState } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import { Button, ErrorBanner, Input, Modal } from '@/components/ui';
import { cn } from '@/lib/cn';
import { personalApi, type PersonalList } from '../api';
import { LIST_ICONS, listsKey } from '../lists';

/** Create or rename a personal list and pick its icon. */
export function ListModal({ open, list, onClose }: { open: boolean; list?: PersonalList; onClose: () => void }) {
  const qc = useQueryClient();
  const navigate = useNavigate();
  const [name, setName] = useState('');
  const [icon, setIcon] = useState('list');
  const [key, setKey] = useState<string | null>(null);
  const current = open ? (list?.id ?? 'new') : null;
  if (current !== key) {
    setKey(current);
    setName(list?.name ?? '');
    setIcon(list?.icon ?? 'list');
  }

  const save = useMutation({
    mutationFn: () => (list ? personalApi.updateList(list.id, { name: name.trim(), icon }) : personalApi.createList({ name: name.trim(), icon })),
    onSuccess: async (saved) => {
      await qc.invalidateQueries({ queryKey: listsKey });
      onClose();
      if (!list) navigate(`/lists/${saved.id}`);
    },
  });

  return (
    <Modal open={open} onClose={onClose} size="sm" title={list ? 'Rename list' : 'New list'}
           description={list ? undefined : 'It shows in your menu under Personal.'}
           footer={<>
             <Button variant="secondary" onClick={onClose}>Cancel</Button>
             <Button onClick={() => save.mutate()} disabled={!name.trim()} loading={save.isPending}>{list ? 'Save' : 'Create list'}</Button>
           </>}>
      <form className="flex flex-col gap-4" onSubmit={(e) => { e.preventDefault(); if (name.trim()) save.mutate(); }}>
        <ErrorBanner error={save.error} />
        <Input label="Name" value={name} maxLength={60} placeholder="Books to read" onChange={(e) => setName(e.target.value)} autoFocus />
        <fieldset>
          <legend className="label mb-2">Icon</legend>
          <div className="grid grid-cols-7 gap-2">
            {Object.entries(LIST_ICONS).map(([k, { icon: Icon, label }]) => (
              <button key={k} type="button" onClick={() => setIcon(k)} aria-pressed={icon === k} aria-label={label} title={label}
                      className={cn('flex h-10 items-center justify-center rounded-xl border transition-colors',
                        icon === k ? 'border-brand bg-brand/10 text-brand' : 'border-border text-muted hover:bg-surface-2')}>
                <Icon className="h-4 w-4" />
              </button>
            ))}
          </div>
        </fieldset>
      </form>
    </Modal>
  );
}
