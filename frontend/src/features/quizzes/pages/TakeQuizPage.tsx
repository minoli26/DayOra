import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft, ArrowRight, CheckCircle2, Send } from 'lucide-react';
import { Badge, Button, ErrorBanner, ProgressBar, Spinner, Textarea } from '@/components/ui';
import { cn } from '@/lib/cn';
import { DIFFICULTY_LABEL, OPTION_LETTERS, quizApi, quizKeys, type AnswerInput } from '../api';

/** E12-05 one question at a time; MCQs are graded automatically, short answers by AI or by you. */
export function TakeQuizPage() {
  const { id = '' } = useParams();
  const qc = useQueryClient();
  const navigate = useNavigate();
  const { data: quiz, isLoading, error } = useQuery({ queryKey: quizKeys.quiz(id), queryFn: () => quizApi.get(id), staleTime: Infinity });
  const [index, setIndex] = useState(0);
  const [answers, setAnswers] = useState<Record<string, AnswerInput>>({});
  const submit = useMutation({
    mutationFn: () => quizApi.submit(id, quiz!.questions.map((q) => answers[q.id] ?? { questionId: q.id })),
    onSuccess: (r) => {
      qc.invalidateQueries({ queryKey: quizKeys.all });
      qc.invalidateQueries({ queryKey: ['flashcards'] });
      navigate(`/quiz-results/${r.id}`, { replace: true });
    },
  });

  if (isLoading) return <Spinner />;
  if (!quiz) return <ErrorBanner error={error} />;
  const q = quiz.questions[index];
  const a = answers[q.id];
  const answered = quiz.questions.filter((x) => answers[x.id]?.choiceIndex != null || (answers[x.id]?.text ?? '').trim()).length;
  const last = index === quiz.questions.length - 1;
  const set = (patch: Partial<AnswerInput>) => setAnswers((s) => ({ ...s, [q.id]: { ...s[q.id], questionId: q.id, ...patch } }));

  return (
    <div className="mx-auto max-w-3xl">
      <Link to="/quizzes" className="mb-3 inline-flex items-center gap-1 text-sm text-muted hover:text-fg"><ArrowLeft className="h-4 w-4" /> All quizzes</Link>
      <div className="mb-4 flex flex-wrap items-center justify-between gap-2">
        <h1 className="text-xl font-extrabold tracking-tight sm:text-2xl">{quiz.title}</h1>
        <div className="flex gap-1.5"><Badge tone="brand">{DIFFICULTY_LABEL[quiz.difficulty]}</Badge><Badge>{answered}/{quiz.questions.length} answered</Badge></div>
      </div>
      <ProgressBar value={((index + 1) / quiz.questions.length) * 100} tone="brand" label="Quiz progress" />
      <section aria-label={`Question ${index + 1}`} className="mt-5 rounded-3xl border border-border bg-surface p-6 shadow-pop sm:p-8">
        <div className="flex items-center justify-between gap-2 text-xs font-semibold uppercase tracking-wide text-muted">
          <span>Question {index + 1} of {quiz.questions.length}</span>
          <span className="normal-case">{q.kind === 'MCQ' ? 'Choose one' : 'Short answer'} · {q.topic}</span>
        </div>
        <p className="mt-3 whitespace-pre-wrap text-lg font-semibold leading-relaxed sm:text-xl">{q.prompt}</p>
        {q.kind === 'MCQ' ? (
          <div role="radiogroup" aria-label="Options" className="mt-5 grid gap-3">
            {q.options!.map((opt, i) => {
              const on = a?.choiceIndex === i;
              return (
                <button key={i} type="button" role="radio" aria-checked={on} onClick={() => set({ choiceIndex: i })}
                        className={cn('flex items-center gap-3 rounded-2xl border-2 p-4 text-left transition',
                          on ? 'border-indigo-500 bg-indigo-500/10 shadow-md' : 'border-border hover:border-indigo-400 hover:bg-surface-2')}>
                  <span className={cn('flex h-8 w-8 shrink-0 items-center justify-center rounded-full text-sm font-bold',
                    on ? 'bg-gradient-to-br from-indigo-600 to-violet-600 text-white' : 'bg-surface-2 text-muted')}>{OPTION_LETTERS[i]}</span>
                  <span className="font-medium">{opt}</span>
                  {on && <CheckCircle2 className="ml-auto h-5 w-5 shrink-0 text-indigo-600" aria-hidden />}
                </button>
              );
            })}
          </div>
        ) : (
          <div className="mt-5">
            <Textarea label="Your answer" rows={4} maxLength={2000} value={a?.text ?? ''} placeholder="Answer in one or two sentences"
                      onChange={(e) => set({ text: e.target.value })} />
          </div>
        )}
      </section>
      <ErrorBanner error={submit.error} />
      <div className="mt-5 flex items-center justify-between gap-3">
        <Button variant="secondary" icon={<ArrowLeft className="h-4 w-4" />} disabled={index === 0} onClick={() => setIndex(index - 1)}>Back</Button>
        <div className="hidden gap-1.5 sm:flex" aria-hidden>
          {quiz.questions.map((x, i) => (
            <span key={x.id} className={cn('h-2.5 w-2.5 rounded-full', i === index ? 'bg-indigo-600' : answers[x.id] ? 'bg-indigo-300' : 'bg-border')} />
          ))}
        </div>
        {last ? (
          <Button icon={<Send className="h-4 w-4" />} loading={submit.isPending} onClick={() => submit.mutate()}>Finish and grade</Button>
        ) : (
          <Button onClick={() => setIndex(index + 1)}>Next <ArrowRight className="h-4 w-4" /></Button>
        )}
      </div>
    </div>
  );
}
