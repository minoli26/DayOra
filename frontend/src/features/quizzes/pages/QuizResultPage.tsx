import { Link, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft, Check, CheckCircle2, Layers, RotateCcw, X, XCircle } from 'lucide-react';
import { Badge, Button, Card, ErrorBanner, Spinner } from '@/components/ui';
import { cn } from '@/lib/cn';
import { MARKED_LABEL, OPTION_LETTERS, quizApi, quizKeys, scoreTone, type AttemptResult, type ResultItem } from '../api';
import { ScoreRing } from '../components/ScoreRing';
import { SourceChip } from '../components/SourceChip';

const HERO = { success: 'from-emerald-600 to-teal-700', warning: 'from-amber-600 to-orange-700', danger: 'from-rose-600 to-red-700' };

/** E12-05 score, the right answers with explanations and source pages, and self-marking of short answers. */
export function QuizResultPage() {
  const { id = '' } = useParams();
  const qc = useQueryClient();
  const { data: r, isLoading, error } = useQuery({ queryKey: quizKeys.attempt(id), queryFn: () => quizApi.attempt(id) });
  const mark = useMutation({
    mutationFn: ({ answerId, correct }: { answerId: string; correct: boolean }) => quizApi.mark(answerId, correct),
    onSuccess: (res: AttemptResult) => {
      qc.setQueryData(quizKeys.attempt(id), (old: AttemptResult | undefined) => ({ ...res, cardsCreated: Math.max(old?.cardsCreated ?? 0, res.cardsCreated) }));
      qc.invalidateQueries({ queryKey: ['quizzes', 'list'] });
      qc.invalidateQueries({ queryKey: ['quizzes', 'weak'] });
      qc.invalidateQueries({ queryKey: quizKeys.overview() });
    },
  });
  if (isLoading) return <Spinner />;
  if (!r) return <ErrorBanner error={error} />;
  const tone = scoreTone(Number(r.score));
  const wrong = r.total - r.correct;
  return (
    <div className="mx-auto max-w-3xl">
      <Link to="/quizzes" className="mb-3 inline-flex items-center gap-1 text-sm text-muted hover:text-fg"><ArrowLeft className="h-4 w-4" /> All quizzes</Link>
      <section aria-label="Your score" className={cn('relative overflow-hidden rounded-3xl bg-gradient-to-br p-6 text-white shadow-glow sm:p-8', HERO[tone])}>
        <div className="pointer-events-none absolute -right-16 -top-20 h-64 w-64 rounded-full bg-white/10 blur-2xl" aria-hidden />
        <div className="relative flex flex-wrap items-center gap-6">
          <ScoreRing score={Number(r.score)} size={120} light />
          <div className="min-w-0 flex-1">
            <p className="text-sm font-medium text-white/85">{r.title}</p>
            <p className="mt-1 text-3xl font-extrabold tracking-tight">{r.correct} of {r.total} correct</p>
            <p className="mt-2 font-semibold">{tone === 'success' ? 'Great work!' : tone === 'warning' ? 'Nearly there - review the ones you missed.' : 'Read the explanations below, then try again.'}</p>
            <div className="mt-4 flex flex-wrap gap-2">
              <Link to={`/quizzes/${r.quizId}`}><Button size="sm" variant="secondary" icon={<RotateCcw className="h-4 w-4" />}>Retake</Button></Link>
              {r.mistakesDeckId && wrong > 0 && <Link to={`/flashcards/${r.mistakesDeckId}`}><Button size="sm" variant="secondary" icon={<Layers className="h-4 w-4" />}>Mistake flashcards</Button></Link>}
            </div>
          </div>
        </div>
      </section>
      {r.cardsCreated > 0 && (
        <p role="status" className="mt-4 flex items-center gap-2 rounded-2xl border border-indigo-500/25 bg-indigo-500/10 p-3 text-sm font-medium">
          <Layers className="h-4 w-4 text-indigo-600" aria-hidden />{r.cardsCreated} new {r.cardsCreated === 1 ? 'flashcard' : 'flashcards'} from your mistakes - spaced repetition will bring them back.
        </p>
      )}
      <ErrorBanner error={mark.error} />
      <ol className="mt-6 flex flex-col gap-4">
        {r.items.map((item) => <ResultCard key={item.questionId} item={item} busy={mark.isPending} onMark={(correct) => item.answerId && mark.mutate({ answerId: item.answerId, correct })} />)}
      </ol>
    </div>
  );
}

function ResultCard({ item, onMark, busy }: { item: ResultItem; onMark: (correct: boolean) => void; busy: boolean }) {
  return (
    <li>
      <Card className={cn('border-l-4', item.correct ? 'border-l-success' : 'border-l-danger')}>
        <div className="flex items-start gap-3">
          {item.correct ? <CheckCircle2 className="mt-0.5 h-6 w-6 shrink-0 text-success" aria-label="Correct" /> : <XCircle className="mt-0.5 h-6 w-6 shrink-0 text-danger" aria-label="Wrong" />}
          <div className="min-w-0 flex-1">
            <p className="text-xs font-semibold uppercase tracking-wide text-muted">Question {item.seq + 1} · {item.topic}</p>
            <p className="mt-1 whitespace-pre-wrap font-semibold">{item.prompt}</p>
            {item.kind === 'MCQ' ? (
              <ul className="mt-3 grid gap-2">
                {item.options!.map((opt, i) => (
                  <li key={i} className={cn('flex items-center gap-2 rounded-xl border px-3 py-2 text-sm',
                    i === item.correctIndex ? 'border-success/40 bg-success/10 font-semibold' : i === item.choiceIndex ? 'border-danger/40 bg-danger/10' : 'border-border text-muted')}>
                    <span className="w-5 font-bold">{OPTION_LETTERS[i]}</span>{opt}
                    {i === item.correctIndex && <Check className="ml-auto h-4 w-4 text-success" aria-label="Right answer" />}
                    {i === item.choiceIndex && i !== item.correctIndex && <X className="ml-auto h-4 w-4 text-danger" aria-label="Your answer" />}
                  </li>
                ))}
              </ul>
            ) : (
              <div className="mt-3 grid gap-2 text-sm">
                <p className="rounded-xl bg-surface-2 p-3"><span className="font-semibold">Your answer: </span>{item.given ?? <em className="text-muted">no answer</em>}</p>
                <p className="rounded-xl bg-success/10 p-3"><span className="font-semibold">Model answer: </span>{item.answer}</p>
                {item.feedback && <p className="text-muted">{item.feedback}</p>}
              </div>
            )}
            {item.explanation && item.explanation !== item.answer && <p className="mt-3 text-sm leading-relaxed text-fg/80">{item.explanation}</p>}
            <div className="mt-3 flex flex-wrap items-center gap-2">
              <SourceChip source={item.source} />
              <Badge>{MARKED_LABEL[item.markedBy]}</Badge>
              {item.kind === 'SHORT' && item.answerId && (
                <Button size="sm" variant="ghost" disabled={busy} onClick={() => onMark(!item.correct)}>
                  {item.correct ? 'Mark as wrong' : 'I was right - mark correct'}
                </Button>
              )}
            </div>
          </div>
        </div>
      </Card>
    </li>
  );
}
