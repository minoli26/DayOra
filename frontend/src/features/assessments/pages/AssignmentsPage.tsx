import { useState } from 'react';
import { PageHeader, Tabs } from '@/components/ui';
import { AssignmentList, ExamList } from '../components/AssessmentLists';

/** E10: all assignments and exams across modules. */
export function AssignmentsPage() {
  const [tab, setTab] = useState<'assignments' | 'exams'>('assignments');
  return (
    <div>
      <PageHeader title="Assignments & exams" description="Track coursework from not started to graded, break it into steps and count down to every exam." />
      <Tabs value={tab} onChange={setTab} tabs={[{ value: 'assignments', label: 'Assignments' }, { value: 'exams', label: 'Exams' }]} />
      {tab === 'assignments' ? <AssignmentList /> : <ExamList />}
    </div>
  );
}
