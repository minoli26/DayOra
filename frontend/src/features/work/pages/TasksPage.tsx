import { useState } from 'react';
import { PageHeader, Tabs } from '@/components/ui';
import { NewTaskButton, TaskBoard, TaskList, TaskMatrix } from '../components/TaskViews';

/** E15: work tasks as a list, a Kanban board or an Eisenhower matrix. */
export function TasksPage() {
  const [tab, setTab] = useState<'list' | 'board' | 'matrix'>('list');
  return (
    <div>
      <PageHeader title="Work tasks" description="Plan work by project, drag tasks across the board and decide what to do first." actions={<NewTaskButton />} />
      <Tabs value={tab} onChange={setTab} tabs={[{ value: 'list', label: 'List' }, { value: 'board', label: 'Board' }, { value: 'matrix', label: 'Priority matrix' }]} />
      {tab === 'list' ? <TaskList /> : tab === 'board' ? <TaskBoard /> : <TaskMatrix />}
    </div>
  );
}
