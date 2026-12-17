import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ListTodo, Plus } from 'lucide-react';
import { Button, EmptyState, ErrorBanner, Input, Select, Spinner } from '@/components/ui';
import { PRIORITY_LABEL, QUADRANTS, STATUSES, STATUS_LABEL, workApi, type Priority, type Quadrant, type Task, type TaskFilter, type TaskStatus } from '../api';
import { DragLanes } from './DragLanes';
import { TaskModal } from './TaskModal';
import { TaskRow } from './TaskCard';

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
  return (
    <div className="flex flex-col gap-4">
      <div className="grid grid-cols-2 gap-3 md:grid-cols-6">
        <Input label="Search" value={f.q ?? ''} onChange={(e) => set({ q: e.target.value || undefined })} placeholder="Title or description" />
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
        <Select label="Due" value={f.due ?? ''} onChange={(e) => set({ due: (e.target.value || undefined) as TaskFilter['due'] })}>
          <option value="">Any time</option>
          <option value="overdue">Overdue</option>
          <option value="today">Due today</option>
          <option value="week">Next 7 days</option>
        </Select>
        <Select label="Sort by" value={f.sort ?? 'due'} onChange={(e) => set({ sort: e.target.value as TaskFilter['sort'] })}>
          <option value="due">Due date</option>
          <option value="priority">Priority</option>
          <option value="created">Newest</option>
          <option value="title">Title</option>
        </Select>
      </div>
      {f.tag && <p className="text-sm">Tag <span className="text-brand">#{f.tag}</span> <button type="button" className="text-muted underline" onClick={() => set({ tag: undefined })}>clear</button></p>}
      <ErrorBanner error={tasks.error} />
      {tasks.isLoading ? <Spinner /> : (tasks.data ?? []).length === 0 ? (
        <EmptyState icon={<ListTodo className="h-6 w-6" />} title="No tasks here" description="Add a task or change the filters."
                    action={<Button icon={<Plus className="h-4 w-4" />} onClick={() => editor.open()}>New task</Button>} />
      ) : (
        <ul className="flex flex-col gap-2">{tasks.data!.map((t) => <TaskRow key={t.id} task={t} onOpen={(x) => editor.open(x)} />)}</ul>
      )}
      {editor.modal}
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
