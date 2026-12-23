import { useRef, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Link } from 'react-router-dom';
import { BrainCircuit, Download, Eye, FileImage, FileText, MessageCircleQuestion, Presentation, RefreshCw, Replace, Trash2, Upload } from 'lucide-react';
import { Badge, Button, Card, ConfirmDialog, EmptyState, ErrorBanner, Input, Modal, Select, Spinner } from '@/components/ui';
import { formatDate } from '@/lib/format';
import { studyApi, studyKeys } from '@/features/study/api';
import { ACCEPT, checkFile, fileSize, KIND_LABEL, materialsApi, type IndexInfo, type Material, type MaterialKind } from '../api';
import { IndexBadge } from './IndexBadge';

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
  const replaceInput = useRef<HTMLInputElement>(null);
  const [replacing, setReplacing] = useState<Material | null>(null);
  // E12-02 files are read in the background after upload; poll while any is still being read
  const indexes = useQuery({
    queryKey: ['materials', 'indexes', shownModule ?? 'all'],
    queryFn: () => materialsApi.indexes(shownModule),
    refetchInterval: (q) => (q.state.data ?? []).some((i) => i.status === 'INDEXING' || i.status === 'PENDING'
      || (i.status === 'NONE' && Date.now() - new Date(data.find((m) => m.id === i.materialId)?.uploadedAt ?? 0).getTime() < 120_000)) ? 2500 : false,
  });
  const indexById = new Map<string, IndexInfo>((indexes.data ?? []).map((i) => [i.materialId, i]));
  const ready = (indexes.data ?? []).filter((i) => i.status === 'READY').length;
  const uploadModule = moduleId ?? (target.moduleId || filter || modules.data?.[0]?.id || '');
  const refresh = () => { qc.invalidateQueries({ queryKey: ['materials'] }); qc.invalidateQueries({ queryKey: ['study'] }); };

  const upload = useMutation({
    mutationFn: (file: File) => materialsApi.upload(uploadModule, file, target.weekNo ? Number(target.weekNo) : undefined),
    onSuccess: refresh,
  });
  const reindex = useMutation({ mutationFn: (m: Material) => materialsApi.index(m.id), onSuccess: refresh });
  const replace = useMutation({
    mutationFn: ({ m, file }: { m: Material; file: File }) => materialsApi.replace(m, file),
    onSuccess: () => { setReplacing(null); refresh(); },
  });
  const onReplaceFile = (file?: File) => {
    if (!file || !replacing) return;
    const msg = checkFile(file);
    setProblem(msg);
    if (!msg) replace.mutate({ m: replacing, file });
  };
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
        <p className="mt-2 text-xs text-muted">PDF, PowerPoint, Word or images, up to 25 MB. Text is read automatically, so you can make quizzes and ask questions about it.</p>
        <input ref={replaceInput} type="file" className="hidden" accept={ACCEPT} aria-label="Replacement file" onChange={(e) => { onReplaceFile(e.target.files?.[0]); e.target.value = ''; }} />
        {problem && <p role="alert" className="mt-2 text-sm text-danger">{problem}</p>}
      </Card>
      {data.length > 0 && (
        <div className="mb-6 flex flex-wrap items-center gap-3 rounded-2xl border border-indigo-500/20 bg-gradient-to-r from-indigo-500/10 via-violet-500/10 to-transparent p-4">
          <span className="flex h-10 w-10 items-center justify-center rounded-xl bg-gradient-to-br from-indigo-600 to-violet-600 text-white shadow-md"><BrainCircuit className="h-5 w-5" aria-hidden /></span>
          <div className="min-w-0 flex-1">
            <p className="font-semibold">{ready} of {data.length} {data.length === 1 ? 'file is' : 'files are'} ready for quizzes</p>
            <p className="text-xs text-muted">Quizzes and answers only use the text of your own files, with page numbers.</p>
          </div>
          <Link to="/quizzes"><Button size="sm" icon={<BrainCircuit className="h-4 w-4" />} disabled={ready === 0}>Make a quiz</Button></Link>
          <Link to="/ask-notes"><Button size="sm" variant="secondary" icon={<MessageCircleQuestion className="h-4 w-4" />} disabled={ready === 0}>Ask my notes</Button></Link>
        </div>
      )}
      <ErrorBanner error={error ?? upload.error ?? open.error ?? remove.error ?? reindex.error ?? replace.error} />
      {isLoading ? <Spinner /> : data.length === 0 ? (
        <EmptyState icon={<FileText className="h-8 w-8" />} title="No lecture materials yet" description="Upload slides and notes so everything for a module is in one place." />
      ) : (
        <div className="flex flex-col gap-6">
          {[...byWeek.entries()].map(([week, list]) => (
            <section key={week}>
              <h3 className="mb-2 text-sm font-semibold text-muted">{week}</h3>
              <ul className="grid gap-3 sm:grid-cols-2 xl:grid-cols-3">
                {list.map((m) => {
                  const Icon = ICON[m.kind];
                  return (
                    <li key={m.id}>
                      <Card className="flex h-full flex-col gap-3 p-4">
                        <div className="flex items-start gap-3">
                        <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl" style={{ backgroundColor: `${m.module?.color ?? '#64748b'}22`, color: m.module?.color }}>
                          <Icon className="h-5 w-5" />
                        </span>
                        <div className="min-w-0 flex-1">
                          <p className="line-clamp-2 break-words font-medium leading-snug" title={m.title}>{m.title}</p>
                          <p className="mt-0.5 truncate text-xs text-muted">{!moduleId && `${m.module?.code} - `}{fileSize(m.sizeBytes)} - {formatDate(m.uploadedAt)}</p>
                        </div>
                        </div>
                        <div className="mt-auto flex flex-wrap items-center gap-1.5">
                          <Badge>{KIND_LABEL[m.kind]}</Badge>
                          <IndexBadge info={indexById.get(m.id)} />
                          <span className="ml-auto flex items-center">
                        {['NONE', 'FAILED', 'EMPTY'].includes(indexById.get(m.id)?.status ?? 'NONE') && !indexes.isLoading && (
                          <Button size="icon" variant="ghost" aria-label={`Read text of ${m.title}`} title="Read the text again"
                                  loading={reindex.isPending && reindex.variables?.id === m.id} onClick={() => reindex.mutate(m)}><RefreshCw className="h-4 w-4" /></Button>
                        )}
                        <Button size="icon" variant="ghost" aria-label={`Replace file of ${m.title}`} title="Replace the file"
                                loading={replace.isPending && replacing?.id === m.id} onClick={() => { setReplacing(m); replaceInput.current?.click(); }}><Replace className="h-4 w-4" /></Button>
                        {m.previewable && <Button size="icon" variant="ghost" aria-label={`Preview ${m.title}`} onClick={() => open.mutate({ m, download: false })}><Eye className="h-4 w-4" /></Button>}
                        <Button size="icon" variant="ghost" aria-label={`Download ${m.title}`} onClick={() => open.mutate({ m, download: true })}><Download className="h-4 w-4" /></Button>
                        <Button size="icon" variant="ghost" aria-label={`Delete ${m.title}`} onClick={() => setDeleting(m)}><Trash2 className="h-4 w-4" /></Button>
                          </span>
                        </div>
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
