import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { Award, BookOpenCheck, FileQuestion, Layers, MessageCircleQuestion, Sparkles, Target, Upload } from 'lucide-react';
import { Button, PageHeader } from '@/components/ui';
import { quizApi, quizKeys } from '../api';
import { QuizGenerator } from '../components/QuizGenerator';
import { QuizList } from '../components/QuizList';
import { ScoreRing } from '../components/ScoreRing';
import { WeakTopicsCard } from '../components/WeakTopicsCard';

/** E12-04 to E12-06: generate quizzes from lecture notes, take them, and see weak topics. */
export function QuizzesPage() {
  const { data: o } = useQuery({ queryKey: quizKeys.overview(), queryFn: quizApi.overview });
  return (
    <div>
      <PageHeader
        title="Quizzes"
        description="Practise with questions made from your own lecture notes. Every question shows the page it came from."
        actions={<Link to="/ask-notes"><Button variant="secondary" icon={<MessageCircleQuestion className="h-4 w-4" />}>Ask my notes</Button></Link>}
        guide={[
          { icon: Upload, title: 'Upload notes', text: 'Add slides or PDFs under Materials. DayOra reads them and keeps page numbers.' },
          { icon: FileQuestion, title: 'Generate and answer', text: 'Pick files or a topic, the number of questions and the difficulty.' },
          { icon: Layers, title: 'Learn from mistakes', text: 'Wrong answers become flashcards and weak topics show what to re-read.' },
        ]}
      />
      <section aria-label="Quiz summary" className="relative mb-6 overflow-hidden rounded-3xl bg-gradient-to-br from-indigo-700 via-violet-700 to-fuchsia-700 p-6 text-white shadow-glow sm:p-8">
        <div className="pointer-events-none absolute -right-16 -top-20 h-64 w-64 rounded-full bg-white/10 blur-2xl" aria-hidden />
        <div className="pointer-events-none absolute -bottom-24 left-1/3 h-56 w-56 rounded-full bg-fuchsia-300/20 blur-3xl" aria-hidden />
        <div className="relative flex flex-wrap items-center gap-6">
          <ScoreRing score={o?.averageScore ?? null} size={120} light label={o?.averageScore == null ? 'No quizzes taken yet' : `Average score ${Math.round(o.averageScore)}%`} />
          <div className="min-w-[13rem] flex-1">
            <p className="text-sm font-medium text-white/85">Your average quiz score</p>
            <p className="mt-1 text-2xl font-extrabold tracking-tight sm:text-3xl">
              {o?.attempts ? (o.averageScore! >= 80 ? 'Excellent recall - keep it up!' : o.averageScore! >= 50 ? 'Good progress - focus on weak topics' : 'Keep practising - every quiz helps')
                : 'Take your first quiz'}
            </p>
            <ul className="mt-4 flex flex-wrap gap-x-6 gap-y-2 text-sm text-white/95">
              <li className="flex items-center gap-2"><BookOpenCheck className="h-4 w-4" aria-hidden />{o?.attempts ?? 0} {o?.attempts === 1 ? 'quiz' : 'quizzes'} taken</li>
              <li className="flex items-center gap-2"><Target className="h-4 w-4" aria-hidden />{o?.questionsAnswered ?? 0} questions answered</li>
              <li className="flex items-center gap-2"><Award className="h-4 w-4" aria-hidden />Best {o?.bestScore == null ? '–' : `${Math.round(o.bestScore)}%`}</li>
              <li className="flex items-center gap-2"><Sparkles className="h-4 w-4" aria-hidden />{o?.aiEnabled ? 'AI questions on' : 'Questions from your notes'}</li>
            </ul>
          </div>
        </div>
      </section>
      <div className="grid gap-6 lg:grid-cols-5">
        <div className="flex flex-col gap-6 lg:col-span-2">
          <QuizGenerator aiEnabled={o?.aiEnabled} />
          <WeakTopicsCard />
        </div>
        <div className="lg:col-span-3">
          <h2 className="mb-3 text-lg font-bold tracking-tight">Your quizzes</h2>
          <QuizList />
        </div>
      </div>
    </div>
  );
}
