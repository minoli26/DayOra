import { useState } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { Eye, EyeOff, Pencil, Plus, Trash2 } from 'lucide-react';
import { Badge, Button, Card, CATEGORY_ICONS, CategoryIcon, ErrorBanner, Input, Modal, PageHeader, Select, Spinner, Toggle } from '@/components/ui';
import { cn } from '@/lib/cn';
import { txApi, type Category } from '../api';
import { useCategories } from '../hooks';

const COLORS = ['#6366f1', '#f97316', '#0ea5e9', '#8b5cf6', '#2563eb', '#ec4899', '#14b8a6', '#f59e0b', '#a855f7', '#ef4444', '#e11d48', '#16a34a', '#64748b'];

type Editing = { mode: 'create'; parentId: string | null } | { mode: 'edit'; category: Category };

/** E02-03 / E02-04: default tree plus custom categories; categories with history are hidden, not deleted. */
export function CategoriesPage() {
  const qc = useQueryClient();
  const [showHidden, setShowHidden] = useState(false);
  const { data: tree = [], isLoading } = useCategories(true);
  const [editing, setEditing] = useState<Editing | null>(null);
  const [error, setError] = useState<unknown>(null);

  const refresh = () => qc.invalidateQueries({ queryKey: ['categories'] });
  const toggleHidden = useMutation({
    mutationFn: (c: Category) => txApi.updateCategory(c.id, { hidden: !c.hidden }),
    onSuccess: refresh,
  });
  const remove = useMutation({
    mutationFn: (c: Category) => txApi.deleteCategory(c.id),
    onSuccess: () => { setError(null); refresh(); },
    onError: setError,
  });

  const visible = (c: Category) => showHidden || !c.hidden;

  return (
    <div>
      <PageHeader title="Categories" description="Ready-made for boarding life. Add your own or hide the ones you never use."
                  actions={<Button icon={<Plus className="h-4 w-4" />} onClick={() => setEditing({ mode: 'create', parentId: null })}>New category</Button>} />
      <div className="mb-4"><Toggle label="Show hidden categories" checked={showHidden} onChange={setShowHidden} /></div>
      <ErrorBanner error={error} />
      {isLoading ? <Spinner /> : (
        <div className="mt-3 grid gap-4 md:grid-cols-2">
          {tree.filter(visible).map((p) => (
            <Card key={p.id} className={p.hidden ? 'opacity-60' : ''}>
              <CategoryRow c={p} onEdit={() => setEditing({ mode: 'edit', category: p })}
                           onToggle={() => toggleHidden.mutate(p)} onDelete={() => remove.mutate(p)} />
              <div className="mt-2 flex flex-col gap-1 border-l-2 border-border pl-3">
                {p.children.filter(visible).map((c) => (
                  <CategoryRow key={c.id} c={c} small onEdit={() => setEditing({ mode: 'edit', category: c })}
                               onToggle={() => toggleHidden.mutate(c)} onDelete={() => remove.mutate(c)} />
                ))}
                <button type="button" onClick={() => setEditing({ mode: 'create', parentId: p.id })}
                        className="flex items-center gap-1 py-1 text-left text-sm text-brand">
                  <Plus className="h-3.5 w-3.5" /> Add sub-category
                </button>
              </div>
            </Card>
          ))}
        </div>
      )}
      <CategoryModal editing={editing} tree={tree} onClose={() => setEditing(null)} onSaved={refresh} />
    </div>
  );
}

function CategoryRow({ c, small, onEdit, onToggle, onDelete }: {
  c: Category; small?: boolean; onEdit: () => void; onToggle: () => void; onDelete: () => void;
}) {
  return (
    <div className="flex items-center gap-2">
      <CategoryIcon name={c.icon} color={c.color} size={small ? 'sm' : 'md'} />
      <span className={cn('min-w-0 flex-1 break-words', small ? 'text-sm' : 'font-medium')}>{c.name}</span>
      {c.hidden && <Badge>Hidden</Badge>}
      <Button variant="ghost" size="icon" aria-label={`Edit ${c.name}`} onClick={onEdit}><Pencil className="h-4 w-4" /></Button>
      <Button variant="ghost" size="icon" aria-label={c.hidden ? `Show ${c.name}` : `Hide ${c.name}`} onClick={onToggle}>
        {c.hidden ? <Eye className="h-4 w-4" /> : <EyeOff className="h-4 w-4" />}
      </Button>
      {!c.system && (
        <Button variant="ghost" size="icon" aria-label={`Delete ${c.name}`} onClick={onDelete}><Trash2 className="h-4 w-4" /></Button>
      )}
    </div>
  );
}

function CategoryModal({ editing, tree, onClose, onSaved }: {
  editing: Editing | null; tree: Category[]; onClose: () => void; onSaved: () => void;
}) {
  const existing = editing?.mode === 'edit' ? editing.category : null;
  const [name, setName] = useState('');
  const [icon, setIcon] = useState('circle');
  const [color, setColor] = useState(COLORS[0]);
  const [parentId, setParentId] = useState<string>('');
  const [lastKey, setLastKey] = useState<string | null>(null);
  const key = editing ? (existing?.id ?? `new-${editing.mode === 'create' ? editing.parentId : ''}`) : null;
  if (key !== lastKey) {
    setLastKey(key);
    setName(existing?.name ?? '');
    setIcon(existing?.icon ?? 'circle');
    setColor(existing?.color ?? COLORS[0]);
    setParentId(editing?.mode === 'create' ? editing.parentId ?? '' : '');
  }

  const save = useMutation({
    mutationFn: () => existing
      ? txApi.updateCategory(existing.id, { name, icon, color })
      : txApi.createCategory({ name, parentId: parentId || null, icon, color }),
    onSuccess: () => { onSaved(); onClose(); },
  });

  return (
    <Modal open={Boolean(editing)} onClose={onClose} title={existing ? 'Edit category' : 'New category'}
           footer={<>
             <Button variant="secondary" onClick={onClose}>Cancel</Button>
             <Button onClick={() => save.mutate()} disabled={!name.trim()} loading={save.isPending}>Save</Button>
           </>}>
      <div className="flex flex-col gap-4">
        <ErrorBanner error={save.error} />
        <Input label="Name" value={name} onChange={(e) => setName(e.target.value)} maxLength={60} />
        {!existing && (
          <Select label="Parent" value={parentId} onChange={(e) => setParentId(e.target.value)}>
            <option value="">None (top-level)</option>
            {tree.map((p) => <option key={p.id} value={p.id}>{p.name}</option>)}
          </Select>
        )}
        <div>
          <p className="label">Icon</p>
          <div className="flex flex-wrap gap-2">
            {Object.keys(CATEGORY_ICONS).map((n) => (
              <button key={n} type="button" onClick={() => setIcon(n)} aria-label={n} aria-pressed={icon === n}
                      className={`rounded-xl p-0.5 ${icon === n ? 'ring-2 ring-brand' : ''}`}>
                <CategoryIcon name={n} color={color} size="sm" />
              </button>
            ))}
          </div>
        </div>
        <div>
          <p className="label">Colour</p>
          <div className="flex flex-wrap gap-2">
            {COLORS.map((c) => (
              <button key={c} type="button" onClick={() => setColor(c)} aria-label={`Colour ${c}`} aria-pressed={color === c}
                      className={`h-7 w-7 rounded-full ${color === c ? 'ring-2 ring-offset-2 ring-offset-surface' : ''}`}
                      style={{ backgroundColor: c, ['--tw-ring-color' as string]: c }} />
            ))}
          </div>
        </div>
      </div>
    </Modal>
  );
}
