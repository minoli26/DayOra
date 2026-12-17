import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { ClipboardList, GraduationCap, Plus } from 'lucide-react';
import { Button, EmptyState, ErrorBanner, Segmented, Spinner } from '@/components/ui';
import { assessmentApi, assessmentKeys, type Assignment, type AssignmentStatus, type Exam } from '../api';
import { AssignmentCard } from './AssignmentCard';
import { AssignmentModal, GradeModal } from './AssignmentModal';
import { ExamCard } from './ExamCard';
import { ExamModal } from './ExamModal';

type Filter = 'open' | 'done' | 'all';
const OPEN: AssignmentStatus[] = ['NOT_STARTED', 'IN_PROGRESS'];

/** Assignment list with filters; used on the Assignments page and the module page. */
export function AssignmentList({ moduleId }: { moduleId?: string }) {
  const { data = [], isLoading, error } = useQuery({ queryKey: assessmentKeys.assignments(moduleId), queryFn: () => assessmentApi.assignments({ moduleId }) });
  const [filter, setFilter] = useState<Filter>('open');
  const [editing, setEditing] = useState<{ a?: Assignment } | null>(null);
  const [grading, setGrading] = useState<Assignment | null>(null);
  const list = data.filter((a) => filter === 'all' || (filter === 'open') === OPEN.includes(a.status));
  return (
    <div>
      <div className="mb-4 flex flex-wrap items-center justify-between gap-2">
        <Segmented value={filter} onChange={setFilter} label="Show" options={[{ value: 'open', label: 'To do' }, { value: 'done', label: 'Submitted & graded' }, { value: 'all', label: 'All' }]} />
        <Button icon={<Plus className="h-4 w-4" />} onClick={() => setEditing({})}>New assignment</Button>
      </div>
      <ErrorBanner error={error} />
      {isLoading ? <Spinner /> : list.length === 0 ? (
        <EmptyState icon={<ClipboardList className="h-8 w-8" />} title={filter === 'open' ? 'Nothing due' : 'No assignments here'} description="Add coursework with its due date, weighting and effort." />
      ) : (
        <div className="grid gap-4 lg:grid-cols-2">
          {list.map((a) => <AssignmentCard key={a.id} assignment={a} onEdit={() => setEditing({ a })} onGrade={() => setGrading(a)} />)}
        </div>
      )}
      <AssignmentModal open={Boolean(editing)} assignment={editing?.a} moduleId={moduleId} onClose={() => setEditing(null)} />
      <GradeModal assignment={grading} onClose={() => setGrading(null)} />
    </div>
  );
}

export function ExamList({ moduleId }: { moduleId?: string }) {
  const { data = [], isLoading, error } = useQuery({ queryKey: assessmentKeys.exams(moduleId), queryFn: () => assessmentApi.exams(moduleId) });
  const [editing, setEditing] = useState<{ e?: Exam } | null>(null);
  const now = Date.now();
  const upcoming = data.filter((e) => new Date(e.startsAt).getTime() > now);
  const past = data.filter((e) => new Date(e.startsAt).getTime() <= now).reverse();
  return (
    <div>
      <div className="mb-4 flex justify-end"><Button icon={<Plus className="h-4 w-4" />} onClick={() => setEditing({})}>New exam</Button></div>
      <ErrorBanner error={error} />
      {isLoading ? <Spinner /> : data.length === 0 ? (
        <EmptyState icon={<GraduationCap className="h-8 w-8" />} title="No exams yet" description="Add mid-terms and finals to see a countdown and track revision topics." />
      ) : (
        <div className="flex flex-col gap-6">
          {upcoming.length > 0 && <section><h2 className="mb-3 font-semibold">Upcoming</h2><div className="grid gap-4 lg:grid-cols-2">{upcoming.map((e) => <ExamCard key={e.id} exam={e} onEdit={() => setEditing({ e })} />)}</div></section>}
          {past.length > 0 && <section><h2 className="mb-3 font-semibold">Past</h2><div className="grid gap-4 lg:grid-cols-2">{past.map((e) => <ExamCard key={e.id} exam={e} onEdit={() => setEditing({ e })} />)}</div></section>}
        </div>
      )}
      <ExamModal open={Boolean(editing)} exam={editing?.e} moduleId={moduleId} onClose={() => setEditing(null)} />
    </div>
  );
}

/** Tab on the module detail page (slot 'study.module.tabs'). */
export function ModuleAssessmentsTab({ moduleId }: { moduleId: string }) {
  return (
    <div className="flex flex-col gap-8">
      <section><h2 className="mb-3 text-lg font-semibold">Assignments</h2><AssignmentList moduleId={moduleId} /></section>
      <section><h2 className="mb-3 text-lg font-semibold">Exams</h2><ExamList moduleId={moduleId} /></section>
    </div>
  );
}
