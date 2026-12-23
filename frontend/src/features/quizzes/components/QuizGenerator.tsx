import { useRef, useState, type DragEvent } from 'react';
import { useNavigate } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Check, FileUp, Loader2, Sparkles, UploadCloud, Wand2 } from 'lucide-react';
import { Button, Card, CardHeader, ErrorBanner, Input, Segmented, Select, Toggle } from '@/components/ui';
import { cn } from '@/lib/cn';
import { studyApi, studyKeys } from '@/features/study/api';
import { ACCEPT, checkFile, materialsApi } from '@/features/materials/api';
import { quizApi, quizKeys, type Difficulty } from '../api';

/** E12-04 choose module, files or a topic, number of questions and difficulty. */
export function QuizGenerator({ moduleId: fixedModule, aiEnabled }: { moduleId?: string; aiEnabled?: boolean }) {
  const qc = useQueryClient();
  const navigate = useNavigate();
  const modules = useQuery({ queryKey: studyKeys.modules(), queryFn: () => studyApi.modules(), enabled: !fixedModule });
  const [picked, setPicked] = useState('');
  const moduleId = fixedModule ?? (picked || modules.data?.[0]?.id || '');
  const materials = useQuery({ queryKey: ['materials', moduleId || 'none'], queryFn: () => materialsApi.list(moduleId), enabled: Boolean(moduleId) });
  // notes uploaded here that are still being read
  const [reading, setReading] = useState<string[]>([]);
  const indexes = useQuery({
    queryKey: ['materials', 'indexes', moduleId || 'none'],
    queryFn: () => materialsApi.indexes(moduleId),
    enabled: Boolean(moduleId),
    // while a new upload is being read, look again every few seconds
    refetchInterval: (q) => ((q.state.data ?? []).some((i) => i.status === 'PENDING' || i.status === 'INDEXING') || reading.length > 0 ? 2500 : false),
  });
  const statusOf = new Map((indexes.data ?? []).map((i) => [i.materialId, i.status]));
  const readyIds = new Set((indexes.data ?? []).filter((i) => i.status === 'READY').map((i) => i.materialId));
  const ready = (materials.data ?? []).filter((m) => readyIds.has(m.id));
  // files of this module that are still being read (just uploaded) or could not be read
  const notReady = (materials.data ?? []).filter((m) => !readyIds.has(m.id));
  const [selected, setSelected] = useState<string[]>([]);
  const [uploadError, setUploadError] = useState<string | null>(null);
  const [dragging, setDragging] = useState(false);
  const fileInput = useRef<HTMLInputElement>(null);

  const upload = useMutation({
    mutationFn: async (files: File[]) => {
      const added: string[] = [];
      for (const f of files) {
        const problem = checkFile(f);
        if (problem) throw new Error(`${f.name}: ${problem}`);
        added.push((await materialsApi.upload(moduleId, f)).id);
      }
      return added;
    },
    onMutate: () => setUploadError(null),
    onSuccess: (ids) => {
      // new notes are picked for the quiz as soon as they are read
      setSelected((s) => [...s, ...ids]);
      setReading((r) => [...r, ...ids]);
      qc.invalidateQueries({ queryKey: ['materials'] });
    },
    onError: (e) => setUploadError(e instanceof Error ? e.message : 'The upload did not work.'),
  });
  const addFiles = (list: FileList | null) => {
    const files = Array.from(list ?? []);
    if (files.length > 0 && moduleId) upload.mutate(files);
  };
  const onDrop = (e: DragEvent) => { e.preventDefault(); setDragging(false); addFiles(e.dataTransfer.files); };
  const stillReading = reading.filter((id) => !readyIds.has(id) && !['FAILED', 'EMPTY'].includes(statusOf.get(id) ?? ''));
  const [topic, setTopic] = useState('');
  const [count, setCount] = useState(8);
  const [difficulty, setDifficulty] = useState<Difficulty>('MEDIUM');
  const [shortAnswers, setShortAnswers] = useState(true);

  const generate = useMutation({
    mutationFn: () => quizApi.generate({
      moduleId, count, difficulty, shortAnswers,
      materialIds: selected.filter((id) => readyIds.has(id)), topic: topic.trim() || undefined,
    }),
    onSuccess: (quiz) => {
      qc.invalidateQueries({ queryKey: quizKeys.all });
      navigate(`/quizzes/${quiz.id}`);
    },
  });
  const toggle = (id: string) => setSelected((s) => (s.includes(id) ? s.filter((x) => x !== id) : [...s, id]));

  return (
    <Card>
      <CardHeader title="New quiz" subtitle={aiEnabled ? 'Questions are written by AI from your own notes' : 'Questions are built from the definitions and facts in your notes'}
                  icon={<Wand2 className="h-4 w-4" />} />
      <div className="flex flex-col gap-4">
        {!fixedModule && (
          <Select label="Module" value={moduleId} onChange={(e) => { setPicked(e.target.value); setSelected([]); }}>
            {(modules.data ?? []).map((m) => <option key={m.id} value={m.id}>{m.code} - {m.name}</option>)}
          </Select>
        )}
        <div>
          <p className="mb-1.5 text-sm font-medium">Lecture notes <span className="font-normal text-muted">(pick files, or none = all ready files)</span></p>
          {ready.length === 0 ? (
            <p className="rounded-xl bg-surface-2 p-3 text-sm text-muted">No notes of this module are ready yet. Upload slides or a PDF below; they are read in a few seconds.</p>
          ) : (
            <div className="flex flex-wrap gap-2">
              {ready.map((m) => {
                const on = selected.includes(m.id);
                return (
                  <button key={m.id} type="button" aria-pressed={on} onClick={() => toggle(m.id)}
                          className={cn('inline-flex items-center gap-1.5 rounded-full border px-3 py-1.5 text-sm transition',
                            on ? 'border-indigo-500 bg-indigo-500/15 font-semibold text-indigo-700 dark:text-indigo-300' : 'border-border hover:border-indigo-400')}>
                    {on && <Check className="h-3.5 w-3.5" aria-hidden />}{m.title}
                  </button>
                );
              })}
            </div>
          )}
          {notReady.length > 0 && (
            <ul className="mt-2 flex flex-wrap gap-2" aria-label="Notes not ready yet">
              {notReady.map((m) => {
                const st = statusOf.get(m.id);
                const failed = st === 'FAILED' || st === 'EMPTY';
                return (
                  <li key={m.id} className={cn('inline-flex items-center gap-1.5 rounded-full border border-dashed px-3 py-1.5 text-sm',
                    failed ? 'border-amber-400 text-amber-700 dark:text-amber-300' : 'border-border text-muted')}>
                    {!failed && <Loader2 className="h-3.5 w-3.5 animate-spin" aria-hidden />}
                    {m.title} · {failed ? (st === 'EMPTY' ? 'no text found' : 'could not be read') : 'reading…'}
                  </li>
                );
              })}
            </ul>
          )}
          <div
            onDragOver={(e) => { e.preventDefault(); setDragging(true); }}
            onDragLeave={() => setDragging(false)}
            onDrop={onDrop}
            className={cn('mt-3 flex flex-wrap items-center gap-3 rounded-2xl border-2 border-dashed p-3 transition',
              dragging ? 'border-indigo-500 bg-indigo-500/10' : 'border-border hover:border-indigo-400')}>
            <span className="grid h-10 w-10 shrink-0 place-items-center rounded-xl bg-indigo-500/10 text-indigo-600 dark:text-indigo-300">
              <UploadCloud className="h-5 w-5" aria-hidden />
            </span>
            <div className="min-w-[10rem] flex-1">
              <p className="text-sm font-semibold">Add new lecture notes</p>
              <p className="text-xs text-muted">Drop a PDF, slides or Word file here, or choose one. It is saved to Materials too.</p>
            </div>
            <Button type="button" size="sm" variant="secondary" icon={<FileUp className="h-4 w-4" />} loading={upload.isPending}
                    disabled={!moduleId} onClick={() => fileInput.current?.click()}>
              Upload notes
            </Button>
            <input ref={fileInput} type="file" accept={ACCEPT} multiple className="hidden" aria-label="Upload lecture notes"
                   onChange={(e) => { addFiles(e.target.files); e.target.value = ''; }} />
          </div>
          {uploadError && <p className="mt-2 text-sm text-rose-600" role="alert">{uploadError}</p>}
          {stillReading.length > 0 && (
            <p className="mt-2 flex items-center gap-2 text-xs text-muted" role="status">
              <Loader2 className="h-3.5 w-3.5 animate-spin" aria-hidden />Reading your new notes. They are picked for this quiz when ready.
            </p>
          )}
        </div>
        <Input label="Topic (optional)" placeholder="e.g. normal forms, hashing" value={topic} maxLength={200} onChange={(e) => setTopic(e.target.value)} />
        <div className="flex flex-col gap-4">
          <div>
            <label htmlFor="quiz-count" className="mb-1.5 flex justify-between text-sm font-medium"><span>Questions</span><span className="font-bold text-indigo-600 dark:text-indigo-300">{count}</span></label>
            <input id="quiz-count" type="range" min={3} max={20} value={count} onChange={(e) => setCount(Number(e.target.value))} className="w-full accent-indigo-600" />
          </div>
          <div>
            <p className="mb-1.5 text-sm font-medium">Difficulty</p>
            <Segmented label="Difficulty" value={difficulty} onChange={setDifficulty}
                       options={[{ value: 'EASY', label: 'Easy' }, { value: 'MEDIUM', label: 'Medium' }, { value: 'HARD', label: 'Hard' }]} />
          </div>
        </div>
        <Toggle checked={shortAnswers} onChange={setShortAnswers} label="Include short-answer questions" description="Typed answers, marked by AI or by you" />
        <ErrorBanner error={generate.error} />
        <Button size="lg" icon={<Sparkles className="h-5 w-5" />} loading={generate.isPending} disabled={!moduleId || ready.length === 0 || stillReading.length > 0} onClick={() => generate.mutate()}>
          {generate.isPending ? 'Writing your quiz…' : 'Generate quiz'}
        </Button>
      </div>
    </Card>
  );
}
