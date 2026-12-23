import { useState } from 'react';
import { useMutation, useQuery } from '@tanstack/react-query';
import { BookOpen, FileSearch, Lightbulb, MessageCircleQuestion, SearchX, Send, Sparkles } from 'lucide-react';
import { Badge, Button, Card, ErrorBanner, PageHeader, Select } from '@/components/ui';
import { cn } from '@/lib/cn';
import { studyApi, studyKeys } from '@/features/study/api';
import { materialsApi } from '@/features/materials/api';
import { notesApi, pageLabel, splitCitations, type AskAnswer } from '../api';

const EXAMPLES = ['What is a foreign key?', 'Explain the difference between 2NF and 3NF', 'What does a hash function do?', 'When should I use microservices?'];

/** E12-07 questions about your own lecture notes, answered only from them, with file and page. */
export function AskNotesPage() {
  const modules = useQuery({ queryKey: studyKeys.modules(), queryFn: () => studyApi.modules() });
  const [moduleId, setModuleId] = useState('');
  const [question, setQuestion] = useState('');
  const [history, setHistory] = useState<{ q: string; a: AskAnswer }[]>([]);
  const ask = useMutation({
    mutationFn: (q: string) => notesApi.ask(q, moduleId),
    onSuccess: (a, q) => { setHistory((h) => [{ q, a }, ...h]); setQuestion(''); },
  });
  const send = (q = question) => { if (q.trim()) ask.mutate(q.trim()); };

  return (
    <div className="mx-auto max-w-4xl">
      <PageHeader
        title="Ask my notes"
        description="Ask anything about your lectures. Answers come only from your uploaded files and show where they were found."
        guide={[
          { icon: MessageCircleQuestion, title: 'Ask in your words', text: 'Type a question the way you would ask a friend.' },
          { icon: FileSearch, title: 'Searched in your files', text: 'DayOra finds the most relevant parts of your notes.' },
          { icon: BookOpen, title: 'Check the source', text: 'Each answer links the file and page, so you can read more.' },
        ]}
      />
      <Card className="relative overflow-hidden border-indigo-500/25 bg-gradient-to-br from-indigo-500/10 via-violet-500/5 to-transparent">
        <form className="flex flex-col gap-3" onSubmit={(e) => { e.preventDefault(); send(); }}>
          <div className="flex flex-col gap-3 sm:flex-row">
            <label htmlFor="ask-question" className="sr-only">Your question</label>
            <input id="ask-question" value={question} maxLength={500} onChange={(e) => setQuestion(e.target.value)} placeholder="e.g. What is a transitive dependency?"
                   className="h-12 min-w-0 flex-1 rounded-2xl border border-border bg-surface px-4 text-base shadow-sm outline-none transition focus:border-indigo-500 focus:ring-4 focus:ring-indigo-500/15" />
            <Button type="submit" size="lg" icon={<Send className="h-5 w-5" />} loading={ask.isPending} disabled={!question.trim()}>Ask</Button>
          </div>
          <div className="flex flex-wrap items-center gap-3">
            <div className="w-full sm:w-64">
              <Select label="Search in" value={moduleId} onChange={(e) => setModuleId(e.target.value)}>
                <option value="">All modules</option>
                {(modules.data ?? []).map((m) => <option key={m.id} value={m.id}>{m.code} - {m.name}</option>)}
              </Select>
            </div>
            <div className="flex flex-wrap gap-2 pt-5">
              {EXAMPLES.map((e) => (
                <button key={e} type="button" onClick={() => { setQuestion(e); send(e); }}
                        className="rounded-full border border-border bg-surface px-3 py-1 text-xs font-medium text-muted transition hover:border-indigo-400 hover:text-fg">
                  <Lightbulb className="mr-1 inline h-3 w-3" aria-hidden />{e}
                </button>
              ))}
            </div>
          </div>
        </form>
      </Card>
      <ErrorBanner error={ask.error} />
      <div className="mt-6 flex flex-col gap-5" aria-live="polite">
        {history.map(({ q, a }, i) => <AnswerCard key={history.length - i} question={q} answer={a} />)}
      </div>
    </div>
  );
}

function AnswerCard({ question, answer }: { question: string; answer: AskAnswer }) {
  const parts = splitCitations(answer.answer);
  const byLabel = new Map(answer.sources.map((s) => [s.label, s]));
  return (
    <article className="animate-fade-in">
      <p className="mb-2 ml-auto w-fit max-w-[85%] rounded-2xl rounded-br-md bg-gradient-to-br from-indigo-600 to-violet-600 px-4 py-2.5 font-medium text-white shadow-md">{question}</p>
      <Card className={cn('rounded-tl-md', !answer.found && 'border-warning/40 bg-warning/5')}>
        {!answer.found ? (
          <div className="flex items-start gap-3">
            <SearchX className="h-6 w-6 shrink-0 text-warning" aria-hidden />
            <div>
              <p className="font-semibold">Not found in your notes</p>
              <p className="mt-1 text-sm text-muted">{answer.answer}</p>
            </div>
          </div>
        ) : (
          <>
            <div className="mb-2 flex items-center gap-2">
              <Badge tone="brand">{answer.mode === 'AI' ? <><Sparkles className="h-3 w-3" aria-hidden />AI answer from your notes</> : <><BookOpen className="h-3 w-3" aria-hidden />Quoted from your notes</>}</Badge>
            </div>
            <p className="leading-relaxed">
              {parts.map((p, i) => typeof p === 'string' ? <span key={i}>{p}</span> : (
                <button key={i} type="button" title={byLabel.get(p.label)?.title}
                        onClick={() => { const s = byLabel.get(p.label); if (s) materialsApi.openAt(s.materialId, s.pageFrom); }}
                        className="mx-0.5 inline-flex items-center rounded-md bg-indigo-500/15 px-1.5 text-xs font-bold text-indigo-700 align-middle hover:bg-indigo-500/25 dark:text-indigo-300">{p.label}</button>
              ))}
            </p>
            <div className="mt-4 border-t border-border pt-3">
              <p className="mb-2 text-xs font-semibold uppercase tracking-wide text-muted">Sources</p>
              <ul className="grid gap-2 sm:grid-cols-2">
                {answer.sources.filter((s) => s.cited).map((s) => (
                  <li key={s.label}>
                    <button type="button" onClick={() => materialsApi.openAt(s.materialId, s.pageFrom)}
                            className="w-full rounded-xl border border-border p-3 text-left transition hover:border-indigo-400 hover:bg-surface-2">
                      <p className="flex items-center gap-2 text-sm font-semibold">
                        <span className="rounded-md bg-indigo-500/15 px-1.5 text-xs text-indigo-700 dark:text-indigo-300">{s.label}</span>
                        <span className="truncate">{s.title}</span>
                        <span className="ml-auto shrink-0 text-xs font-normal text-muted">{s.moduleCode ? `${s.moduleCode} · ` : ''}{pageLabel(s)}</span>
                      </p>
                      <p className="mt-1 line-clamp-2 text-xs text-muted">{s.snippet}</p>
                    </button>
                  </li>
                ))}
              </ul>
            </div>
          </>
        )}
      </Card>
    </article>
  );
}
