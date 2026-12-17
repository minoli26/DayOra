import { useRef, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Download, Eye, FileImage, FileText, Presentation, Trash2, Upload } from 'lucide-react';
import { Badge, Button, Card, ConfirmDialog, EmptyState, ErrorBanner, Input, Modal, Select, Spinner } from '@/components/ui';
import { formatDate } from '@/lib/format';
import { studyApi, studyKeys } from '@/features/study/api';
import { ACCEPT, checkFile, fileSize, KIND_LABEL, materialsApi, type Material, type MaterialKind } from '../api';

const ICON: Record<MaterialKind, typeof FileText> = { PDF: FileText, SLIDES: Presentation, DOCUMENT: FileText, IMAGE: FileImage };

/** Upload, list, preview, download and delete lecture files (E12-01). With moduleId it shows one module. */
export function MaterialsView({ moduleId }: { moduleId?: string }) {
  const qc = useQueryClient();
  const modules = useQuery({ queryKey: studyKeys.modules(), queryFn: () => studyApi.modules(), enabled: !moduleId });
  const [filter, setFilter] = useState('');
  const shownModule = moduleId ?? (filter || undefined);
  const { data = [], isLoading, error } = useQuery({ queryKey: ['materials', shownModule ?? 'all'], queryFn: () => materialsApi.list(shownModule) });
  const [target, setTarget] = useState({ moduleId: '', weekNo: '' });
  const [problem, setProblem] = useState<string | null>(null);
  const [preview, setPreview] = useState<{ m: Material; url: string } | null>(null);
  const [deleting, setDeleting] = useState<Material | null>(null);
  const input = useRef<HTMLInputElement>(null);
  const uploadModule = moduleId ?? (target.moduleId || filter || modules.data?.[0]?.id || '');
  const refresh = () => { qc.invalidateQueries({ queryKey: ['materials'] }); qc.invalidateQueries({ queryKey: ['study'] }); };

  const upload = useMutation({
    mutationFn: (file: File) => materialsApi.upload(uploadModule, file, target.weekNo ? Number(target.weekNo) : undefined),
    onSuccess: refresh,
  });
  const remove = useMutation({ mutationFn: (m: Material) => materialsApi.remove(m.id), onSuccess: () => { setDeleting(null); refresh(); } });
  const open = useMutation({
    mutationFn: async ({ m, download }: { m: Material; download: boolean }) => ({ m, download, url: (await materialsApi.link(m.id)).url }),
    onSuccess: ({ m, url, download }) => (download || !m.previewable ? window.open(url, '_blank', 'noopener') : setPreview({ m, url })),
  });

  const onFile = (file?: File) => {
    if (!file) return;
    const msg = checkFile(file);
    setProblem(msg);
    if (!msg) upload.mutate(file);
  };

  const byWeek = new Map<string, Material[]>();
  data.forEach((m) => {
    const k = m.weekNo ? `Week ${m.weekNo}` : 'Other';
    byWeek.set(k, [...(byWeek.get(k) ?? []), m]);
  });

  return (
    <div>
      <Card className="mb-6">
        <div className="flex flex-wrap items-end gap-3">
          {!moduleId && (
            <div className="min-w-[180px] flex-1">
              <Select label="Module" value={uploadModule} onChange={(e) => { setTarget({ ...target, moduleId: e.target.value }); setFilter(e.target.value); }}>
                {(modules.data ?? []).map((m) => <option key={m.id} value={m.id}>{m.code} - {m.name}</option>)}
              </Select>
            </div>
          )}
          <div className="w-28"><Input label="Week (optional)" type="number" min="1" max="52" value={target.weekNo} onChange={(e) => setTarget({ ...target, weekNo: e.target.value })} /></div>
          <Button icon={<Upload className="h-4 w-4" />} disabled={!uploadModule} loading={upload.isPending} onClick={() => input.current?.click()}>Upload file</Button>
          <input ref={input} type="file" className="hidden" accept={ACCEPT} aria-label="Material file" onChange={(e) => { onFile(e.target.files?.[0]); e.target.value = ''; }} />
        </div>
        <p className="mt-2 text-xs text-muted">PDF, PowerPoint, Word or images, up to 25 MB.</p>
        {problem && <p role="alert" className="mt-2 text-sm text-danger">{problem}</p>}
      </Card>
      <ErrorBanner error={error ?? upload.error ?? open.error ?? remove.error} />
      {isLoading ? <Spinner /> : data.length === 0 ? (
        <EmptyState icon={<FileText className="h-8 w-8" />} title="No lecture materials yet" description="Upload slides and notes so everything for a module is in one place." />
      ) : (
        <div className="flex flex-col gap-6">
          {[...byWeek.entries()].map(([week, list]) => (
            <section key={week}>
              <h3 className="mb-2 text-sm font-semibold text-muted">{week}</h3>
              <ul className="grid gap-3 md:grid-cols-2">
                {list.map((m) => {
                  const Icon = ICON[m.kind];
                  return (
                    <li key={m.id}>
                      <Card className="flex items-center gap-3 p-4">
                        <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl" style={{ backgroundColor: `${m.module?.color ?? '#64748b'}22`, color: m.module?.color }}>
                          <Icon className="h-5 w-5" />
                        </span>
                        <div className="min-w-0 flex-1">
                          <p className="truncate font-medium">{m.title}</p>
                          <p className="truncate text-xs text-muted">{!moduleId && `${m.module?.code} - `}{fileSize(m.sizeBytes)} - {formatDate(m.uploadedAt)}</p>
                        </div>
                        <Badge>{KIND_LABEL[m.kind]}</Badge>
                        {m.previewable && <Button size="icon" variant="ghost" aria-label={`Preview ${m.title}`} onClick={() => open.mutate({ m, download: false })}><Eye className="h-4 w-4" /></Button>}
                        <Button size="icon" variant="ghost" aria-label={`Download ${m.title}`} onClick={() => open.mutate({ m, download: true })}><Download className="h-4 w-4" /></Button>
                        <Button size="icon" variant="ghost" aria-label={`Delete ${m.title}`} onClick={() => setDeleting(m)}><Trash2 className="h-4 w-4" /></Button>
                      </Card>
                    </li>
                  );
                })}
              </ul>
            </section>
          ))}
        </div>
      )}
      <Modal open={Boolean(preview)} onClose={() => setPreview(null)} title={preview?.m.title ?? ''} size="lg">
        {preview && (preview.m.kind === 'IMAGE'
          ? <img src={preview.url} alt={preview.m.title} className="mx-auto max-h-[70vh] rounded-xl" />
          : <iframe src={preview.url} title={preview.m.title} className="h-[70vh] w-full rounded-xl border border-border" />)}
      </Modal>
      <ConfirmDialog open={Boolean(deleting)} title="Delete this file?" message={deleting?.fileName} loading={remove.isPending}
                     onCancel={() => setDeleting(null)} onConfirm={() => deleting && remove.mutate(deleting)} />
    </div>
  );
}

export function ModuleMaterialsTab({ moduleId }: { moduleId: string }) {
  return <MaterialsView moduleId={moduleId} />;
}
