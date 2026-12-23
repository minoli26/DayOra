import { QuizGenerator } from './QuizGenerator';
import { QuizList } from './QuizList';
import { WeakTopicsCard } from './WeakTopicsCard';

/** Module page tab: weak topics of this module (E12-06), its quizzes and a generator. */
export function ModuleQuizzesTab({ moduleId }: { moduleId: string }) {
  return (
    <div className="grid gap-6 lg:grid-cols-5">
      <div className="flex flex-col gap-6 lg:col-span-3">
        <WeakTopicsCard moduleId={moduleId} />
        <QuizList moduleId={moduleId} />
      </div>
      <div className="lg:col-span-2"><QuizGenerator moduleId={moduleId} /></div>
    </div>
  );
}
