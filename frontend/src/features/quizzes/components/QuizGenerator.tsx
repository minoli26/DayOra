import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Check, Sparkles, Wand2 } from 'lucide-react';
import { Button, Card, CardHeader, ErrorBanner, Input, Segmented, Select, Toggle } from '@/components/ui';
import { cn } from '@/lib/cn';
import { studyApi, studyKeys } from '@/features/study/api';
import { materialsApi } from '@/features/materials/api';
import { quizApi, quizKeys, type Difficulty } from '../api';

/** E12-04 choose module, files or a topic, number of questions and difficulty. */
export function QuizGenerator({ moduleId: fixedModule, aiEnabled }: { moduleId?: string; aiEnabled?: boolean }) {
  const qc = useQueryClient();
  const navigate = useNavigate();
  const modules = useQuery({ queryKey: studyKeys.modules(), queryFn: () => studyApi.modules(), enabled: !fixedModule });
  const [picked, setPicked] = useState('');
  const moduleId = fixedModule ?? (picked || modules.data?.[0]?.id || '');
  const materials = useQuery({ queryKey: ['materials', moduleId || 'none'], queryFn: () => materialsApi.list(moduleId), enabled: Boolean(moduleId) });
  const indexes = useQuery({ queryKey: ['materials', 'indexes', moduleId || 'none'], queryFn: () => materialsApi.indexes(moduleId), enabled: Boolean(moduleId) });
  const readyIds = new Set((indexes.data ?? []).filter((i) => i.status === 'READY').map((i) => i.materialId));
  const ready = (materials.data ?? []).filter((m) => readyIds.has(m.id));
  const [selected, setSelected] = useState<string[]>([]);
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
          <p className="mb-1.5 text-sm font-medium">Files <span className="font-normal text-muted">(none selected = all ready files)</span></p>
          {ready.length === 0 ? (
            <p className="rounded-xl bg-surface-2 p-3 text-sm text-muted">No files of this module are ready yet. Upload slides or notes under Materials; they are read in a few seconds.</p>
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
        <Button size="lg" icon={<Sparkles className="h-5 w-5" />} loading={generate.isPending} disabled={!moduleId || ready.length === 0} onClick={() => generate.mutate()}>
          {generate.isPending ? 'Writing your quiz…' : 'Generate quiz'}
        </Button>
      </div>
    </Card>
  );
}
