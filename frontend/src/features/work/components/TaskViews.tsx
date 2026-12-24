import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ChevronDown, ChevronUp, ListTodo, Plus, SlidersHorizontal } from 'lucide-react';
import { cn } from '@/lib/cn';
import { Button, EmptyState, ErrorBanner, Input, Select, Spinner } from '@/components/ui';
import { PRIORITY_LABEL, QUADRANTS, STATUSES, STATUS_LABEL, workApi, type Priority, type Quadrant, type Task, type TaskFilter, type TaskStatus } from '../api';
import { DragLanes } from './DragLanes';
import { TaskModal } from './TaskModal';
import { TaskRow } from './TaskCard';

const DUE_CHOICES = [
  { value: '', label: 'All' },
  { value: 'overdue', label: 'Overdue' },
  { value: 'today', label: 'Today' },
  { value: 'week', label: 'Next 7 days' },
];

function useEditor() {
  const [editing, setEditing] = useState<{ task?: Task; status?: TaskStatus } | null>(null);
  const modal = <TaskModal open={editing !== null} task={editing?.task} status={editing?.status} onClose={() => setEditing(null)} />;
  return { open: (task?: Task, status?: TaskStatus) => setEditing({ task, status }), modal };
}

/** List view with filters and sorting (E15-01, E15-02). */
export function TaskList() {
  const [f, setF] = useState<TaskFilter>({ sort: 'due' });
  const projects = useQuery({ queryKey: ['work', 'projects', false], queryFn: () => workApi.projects(false) });
  const tasks = useQuery({ queryKey: ['work', 'tasks', f], queryFn: () => workApi.tasks(f) });
  const editor = useEditor();
  const set = (patch: Partial<TaskFilter>) => setF({ ...f, ...patch });
  const [more, setMore] = useState(false);
  const extra = [f.projectId, f.status, f.priority].filter(Boolean).length;
  return (
    <div className="flex flex-col gap-4">
      {/* search and the common "when" choices up front; the rest opens on request */}
      <div className="flex flex-wrap items-end gap-3">
        <div className="min-w-[12rem] flex-1">
          <Input label="Search" value={f.q ?? ''} onChange={(e) => set({ q: e.target.value || undefined })} placeholder="Title or description" />
        </div>
        <div role="group" aria-label="Due" className="flex flex-wrap gap-1 rounded-2xl border border-border/70 bg-surface p-1">
          {DUE_CHOICES.map((d) => (
            <button key={d.label} type="button" aria-pressed={(f.due ?? '') === d.value} onClick={() => set({ due: (d.value || undefined) as TaskFilter['due'] })}
                    className={cn('rounded-xl px-3 py-1.5 text-sm font-medium transition', (f.due ?? '') === d.value ? 'bg-brand text-brand-fg shadow-sm' : 'text-muted hover:text-fg')}>
              {d.label}
            </button>
          ))}
        </div>
        <Button variant="ghost" icon={<SlidersHorizontal className="h-4 w-4" />} aria-expanded={more} onClick={() => setMore((m) => !m)}>
          More filters{extra > 0 ? ` (${extra})` : ''}
        </Button>
      </div>
      {more && (
        <div className="card grid grid-cols-2 gap-3 p-4 md:grid-cols-4">
          <Select label="Project" value={f.projectId ?? ''} onChange={(e) => set({ projectId: e.target.value || undefined })}>
            <option value="">All projects</option>
            {(projects.data ?? []).map((p) => <option key={p.id} value={p.id}>{p.name}</option>)}
          </Select>
          <Select label="Status" value={f.status ?? ''} onChange={(e) => set({ status: (e.target.value || undefined) as TaskStatus | undefined })}>
            <option value="">Any status</option>
            {STATUSES.map((s) => <option key={s} value={s}>{STATUS_LABEL[s]}</option>)}
          </Select>
          <Select label="Priority" value={f.priority ?? ''} onChange={(e) => set({ priority: (e.target.value || undefined) as Priority | undefined })}>
            <option value="">Any priority</option>
            {(Object.keys(PRIORITY_LABEL) as Priority[]).map((p) => <option key={p} value={p}>{PRIORITY_LABEL[p]}</option>)}
          </Select>
          <Select label="Sort by" value={f.sort ?? 'due'} onChange={(e) => set({ sort: e.target.value as TaskFilter['sort'] })}>
            <option value="due">Due date</option>
            <option value="priority">Priority</option>
            <option value="created">Newest</option>
            <option value="title">Title</option>
          </Select>
        </div>
      )}
      {f.tag && <p className="text-sm">Tag <span className="text-brand">#{f.tag}</span> <button type="button" className="text-muted underline" onClick={() => set({ tag: undefined })}>clear</button></p>}
      <ErrorBanner error={tasks.error} />
      {tasks.isLoading ? <Spinner /> : (tasks.data ?? []).length === 0 ? (
        <EmptyState icon={<ListTodo className="h-6 w-6" />} title="No tasks here" description="Add a task or change the filters."
                    action={<Button icon={<Plus className="h-4 w-4" />} onClick={() => editor.open()}>New task</Button>} />
      ) : (
        <TaskGroups tasks={tasks.data!} splitDone={!f.status} onOpen={(x) => editor.open(x)} />
      )}
      {editor.modal}
    </div>
  );
}

/** Open tasks first; finished ones fold away underneath so the list shows what is left to do. */
function TaskGroups({ tasks, splitDone, onOpen }: { tasks: Task[]; splitDone: boolean; onOpen: (t: Task) => void }) {
  const [showDone, setShowDone] = useState(false);
  const open = splitDone ? tasks.filter((t) => t.status !== 'DONE') : tasks;
  const done = splitDone ? tasks.filter((t) => t.status === 'DONE') : [];
  return (
    <div className="flex flex-col gap-3">
      {open.length > 0 ? (
        <ul className="flex flex-col gap-2">{open.map((t) => <TaskRow key={t.id} task={t} onOpen={onOpen} />)}</ul>
      ) : (
        <p className="rounded-2xl bg-success/10 p-4 text-sm text-success">Nothing left to do here. Well done!</p>
      )}
      {done.length > 0 && (
        <div>
          <button type="button" aria-expanded={showDone} onClick={() => setShowDone(!showDone)}
            className="flex items-center gap-1.5 text-sm font-medium text-muted hover:text-fg">
            {showDone ? <ChevronUp className="h-4 w-4" /> : <ChevronDown className="h-4 w-4" />}
            {showDone ? 'Hide' : 'Show'} {done.length} finished {done.length === 1 ? 'task' : 'tasks'}
          </button>
          {showDone && <ul className="mt-2 flex flex-col gap-2 opacity-80">{done.map((t) => <TaskRow key={t.id} task={t} onOpen={onOpen} />)}</ul>}
        </div>
      )}
    </div>
  );
}

/** Kanban board: drag a card to another column to change its status (E15-03). */
export function TaskBoard({ projectId }: { projectId?: string }) {
  const qc = useQueryClient();
  const tasks = useQuery({ queryKey: ['work', 'tasks', { projectId, board: true }], queryFn: () => workApi.tasks({ projectId, sort: 'priority' }) });
  const editor = useEditor();
  const move = useMutation({
    mutationFn: ({ id, status }: { id: string; status: TaskStatus }) => workApi.move(id, { status }),
    onSettled: () => qc.invalidateQueries({ queryKey: ['work'] }),
  });
  const list = tasks.data ?? [];
  const lanes = STATUSES.map((s) => ({ key: s, title: STATUS_LABEL[s], tasks: list.filter((t) => t.status === s).sort((a, b) => a.sortOrder - b.sortOrder) }));
  if (tasks.isLoading) return <Spinner />;
  return (
    <div className="flex flex-col gap-3">
      <ErrorBanner error={tasks.error ?? move.error} />
      <DragLanes lanes={lanes} columns="md:grid-cols-2 xl:grid-cols-4" onOpen={(t) => editor.open(t)}
                 onMove={(id, to) => move.mutate({ id, status: to as TaskStatus })}
                 laneFooter={(l) => <Button variant="ghost" size="sm" icon={<Plus className="h-4 w-4" />} onClick={() => editor.open(undefined, l.key as TaskStatus)}>Add</Button>} />
      {editor.modal}
    </div>
  );
}

/** Eisenhower matrix: drag between quadrants to change importance / urgency (E15-05). */
export function TaskMatrix() {
  const qc = useQueryClient();
  const tasks = useQuery({ queryKey: ['work', 'tasks', { open: true }], queryFn: () => workApi.tasks({ sort: 'due' }) });
  const editor = useEditor();
  const move = useMutation({
    mutationFn: ({ id, q }: { id: string; q: Quadrant }) => workApi.quadrant(id, q),
    onSettled: () => qc.invalidateQueries({ queryKey: ['work'] }),
  });
  const open = (tasks.data ?? []).filter((t) => t.status !== 'DONE');
  const lanes = QUADRANTS.map((q) => ({ key: q.key, title: q.title, hint: q.hint, className: q.tone, tasks: open.filter((t) => t.quadrant === q.key) }));
  if (tasks.isLoading) return <Spinner />;
  return (
    <div className="flex flex-col gap-3">
      <p className="text-sm text-muted">Tasks without an urgent flag count as urgent when they are due within 2 days.</p>
      <ErrorBanner error={tasks.error ?? move.error} />
      <DragLanes lanes={lanes} columns="md:grid-cols-2" onOpen={(t) => editor.open(t)} onMove={(id, to) => move.mutate({ id, q: to as Quadrant })} />
      {editor.modal}
    </div>
  );
}

export function NewTaskButton() {
  const editor = useEditor();
  return <><Button icon={<Plus className="h-4 w-4" />} onClick={() => editor.open()}>New task</Button>{editor.modal}</>;
}
