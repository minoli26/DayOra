import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { BrainCircuit, Eye, Play, RotateCcw, Sparkles, Trash2 } from 'lucide-react';
import { Badge, Button, Card, EmptyState, ErrorBanner, Spinner } from '@/components/ui';
import { formatDate } from '@/lib/format';
import { DIFFICULTY_LABEL, quizApi, quizKeys } from '../api';
import { ScoreRing } from './ScoreRing';

const DIFF_TONE = { EASY: 'success', MEDIUM: 'brand', HARD: 'danger' } as const;

/** E12-05 quizzes with their best and last score. */
export function QuizList({ moduleId }: { moduleId?: string }) {
  const qc = useQueryClient();
  const { data = [], isLoading, error } = useQuery({ queryKey: quizKeys.list(moduleId), queryFn: () => quizApi.list(moduleId) });
  const remove = useMutation({ mutationFn: (id: string) => quizApi.remove(id), onSuccess: () => qc.invalidateQueries({ queryKey: quizKeys.all }) });
  if (isLoading) return <Spinner />;
  return (
    <div>
      <ErrorBanner error={error ?? remove.error} />
      {data.length === 0 ? (
        <EmptyState icon={<BrainCircuit className="h-8 w-8" />} title="No quizzes yet" description="Generate your first quiz from your lecture notes. Wrong answers turn into flashcards automatically." />
      ) : (
        <ul className="flex flex-col gap-3">
          {data.map((q) => (
            <li key={q.id}>
              <Card className="card-hover p-4">
                <div className="flex flex-wrap items-center gap-x-4 gap-y-3">
                  <ScoreRing score={q.lastScore} size={64} label={q.lastScore == null ? 'Not taken yet' : `Last score ${Math.round(q.lastScore)}%`} />
                  <div className="min-w-0 flex-1">
                    <p className="truncate font-semibold" title={q.title}>{q.title}</p>
                    <div className="mt-1 flex flex-wrap items-center gap-1.5 text-xs text-muted">
                      <Badge tone={DIFF_TONE[q.difficulty]}>{DIFFICULTY_LABEL[q.difficulty]}</Badge>
                      {q.generatedBy !== 'LOCAL' && <Badge tone="brand"><Sparkles className="h-3 w-3" aria-hidden />AI</Badge>}
                      <span>{q.questionCount} questions · {formatDate(q.createdAt, { day: 'numeric', month: 'short' })}</span>
                    </div>
                    <p className="mt-1 text-xs text-muted">
                      {q.attempts > 0 ? `${q.attempts} ${q.attempts === 1 ? 'attempt' : 'attempts'} · best ${Math.round(q.bestScore ?? 0)}%` : 'Not taken yet'}
                    </p>
                  </div>
                  {/* on a phone the buttons move to their own row so nothing is pushed off the screen */}
                  <div className="flex w-full items-center justify-end gap-2 sm:w-auto sm:shrink-0">
                    {q.lastAttemptId && <Link to={`/quiz-results/${q.lastAttemptId}`}><Button size="sm" variant="secondary" icon={<Eye className="h-4 w-4" />}>Review</Button></Link>}
                    <Link to={`/quizzes/${q.id}`}><Button size="sm" icon={q.attempts ? <RotateCcw className="h-4 w-4" /> : <Play className="h-4 w-4" />}>{q.attempts ? 'Retake' : 'Start'}</Button></Link>
                    <Button size="icon" variant="ghost" aria-label={`Delete ${q.title}`} onClick={() => remove.mutate(q.id)}><Trash2 className="h-4 w-4" /></Button>
                  </div>
                </div>
              </Card>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
