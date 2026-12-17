import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Archive, ArchiveRestore, FolderKanban, Pencil, Plus } from 'lucide-react';
import { Button, Card, ConfirmDialog, EmptyState, ErrorBanner, Input, Modal, PageHeader, ProgressBar, Spinner, Tabs, Textarea } from '@/components/ui';
import { formatDate } from '@/lib/format';
import { PROJECT_COLORS, workApi, type Project } from '../api';
import { TaskBoard } from '../components/TaskViews';



function ProjectModal({ open, project, onClose }: { open: boolean; project?: Project; onClose: () => void }) {
  const qc = useQueryClient();
  const init = () => ({ name: project?.name ?? '', description: project?.description ?? '', color: project?.color ?? PROJECT_COLORS[0], deadline: project?.deadline ?? '' });
  const [form, setForm] = useState(init);
  const [key, setKey] = useState<string | null>(null);
  const k = open ? project?.id ?? 'new' : null;
  if (k !== key) { setKey(k); setForm(init()); }
  const [deleting, setDeleting] = useState(false);
  const done = () => { qc.invalidateQueries({ queryKey: ['work'] }); onClose(); };
  const save = useMutation({
    mutationFn: () => {
      const req = { name: form.name.trim(), description: form.description || undefined, color: form.color, deadline: form.deadline || null };
      return project ? workApi.updateProject(project.id, req) : workApi.createProject(req);
    },
    onSuccess: done,
  });
  const remove = useMutation({ mutationFn: () => workApi.removeProject(project!.id), onSuccess: () => { setDeleting(false); done(); } });
  return (
    <>
      <Modal open={open} onClose={onClose} title={project ? 'Edit project' : 'New project'}
             footer={<>
               {project && <Button variant="ghost" className="mr-auto text-danger" onClick={() => setDeleting(true)}>Delete</Button>}
               <Button variant="secondary" onClick={onClose}>Cancel</Button>
               <Button onClick={() => save.mutate()} disabled={!form.name.trim()} loading={save.isPending}>Save</Button>
             </>}>
        <div className="flex flex-col gap-4">
          <ErrorBanner error={save.error} />
          <Input label="Name" value={form.name} maxLength={100} onChange={(e) => setForm({ ...form, name: e.target.value })} placeholder="Part-time job" />
          <Input label="Deadline (optional)" type="date" value={form.deadline} onChange={(e) => setForm({ ...form, deadline: e.target.value })} />
          <div>
            <span className="mb-1.5 block text-sm font-medium">Colour</span>
            <div className="flex flex-wrap gap-2">
              {PROJECT_COLORS.map((c) => (
                <button key={c} type="button" aria-label={`Colour ${c}`} aria-pressed={form.color === c} onClick={() => setForm({ ...form, color: c })}
                        className={`h-7 w-7 rounded-full ring-offset-2 ${form.color === c ? 'ring-2 ring-brand' : ''}`} style={{ background: c }} />
              ))}
            </div>
          </div>
          <Textarea label="Description (optional)" rows={3} value={form.description} onChange={(e) => setForm({ ...form, description: e.target.value })} />
        </div>
      </Modal>
      <ConfirmDialog open={deleting} title="Delete project?" message="Its tasks are kept but no longer belong to a project." loading={remove.isPending}
                     onCancel={() => setDeleting(false)} onConfirm={() => remove.mutate()} />
    </>
  );
}

/** E15-02: group tasks into projects with progress and an optional deadline. */
export function ProjectsPage() {
  const qc = useQueryClient();
  const [tab, setTab] = useState<'active' | 'archived'>('active');
  const [editing, setEditing] = useState<{ project?: Project } | null>(null);
  const [board, setBoard] = useState<Project | null>(null);
  const projects = useQuery({ queryKey: ['work', 'projects', tab === 'archived'], queryFn: () => workApi.projects(tab === 'archived') });
  const archive = useMutation({ mutationFn: (p: Project) => workApi.archiveProject(p.id, !p.archived), onSuccess: () => qc.invalidateQueries({ queryKey: ['work'] }) });
  return (
    <div>
      <PageHeader title="Projects" description="Group work tasks and watch each project move to done."
                  actions={<Button icon={<Plus className="h-4 w-4" />} onClick={() => setEditing({})}>New project</Button>} />
      <Tabs value={tab} onChange={setTab} tabs={[{ value: 'active', label: 'Active' }, { value: 'archived', label: 'Archived' }]} />
      <ErrorBanner error={projects.error ?? archive.error} />
      {projects.isLoading ? <Spinner /> : (projects.data ?? []).length === 0 ? (
        <EmptyState icon={<FolderKanban className="h-6 w-6" />} title={tab === 'active' ? 'No projects yet' : 'Nothing archived'}
                    description="Projects keep related tasks together." />
      ) : (
        <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
          {projects.data!.map((p) => (
            <Card key={p.id} className="flex flex-col gap-3 p-5">
              <div className="flex items-start gap-3">
                <span className="mt-1 h-3 w-3 shrink-0 rounded-full" style={{ background: p.color }} />
                <div className="min-w-0 flex-1">
                  <h3 className="font-semibold">{p.name}</h3>
                  {p.description && <p className="text-sm text-muted">{p.description}</p>}
                </div>
                <Button variant="ghost" size="icon" aria-label={`Edit ${p.name}`} onClick={() => setEditing({ project: p })}><Pencil className="h-4 w-4" /></Button>
                <Button variant="ghost" size="icon" aria-label={p.archived ? `Restore ${p.name}` : `Archive ${p.name}`} onClick={() => archive.mutate(p)}>
                  {p.archived ? <ArchiveRestore className="h-4 w-4" /> : <Archive className="h-4 w-4" />}
                </Button>
              </div>
              <ProgressBar value={p.progress} tone={p.progress >= 100 ? 'success' : 'brand'} label={`${p.name} progress`} />
              <div className="flex items-center justify-between text-xs text-muted">
                <span>{p.doneTasks} of {p.totalTasks} tasks done</span>
                <span>{p.deadline ? `Deadline ${formatDate(p.deadline)}` : 'No deadline'}</span>
                {p.overdueTasks > 0 && <span className="font-medium text-danger">{p.overdueTasks} overdue</span>}
              </div>
              <Button variant="secondary" size="sm" onClick={() => setBoard(p)}>Open board</Button>
            </Card>
          ))}
        </div>
      )}
      <ProjectModal open={editing !== null} project={editing?.project} onClose={() => setEditing(null)} />
      <Modal open={board !== null} onClose={() => setBoard(null)} size="lg" title={board?.name ?? ''}>
        {board && <TaskBoard projectId={board.id} />}
      </Modal>
    </div>
  );
}
