import { useState } from 'react';
import { PageHeader, Tabs } from '@/components/ui';
import { PomodoroTimer } from '../components/PomodoroTimer';
import { LogList, SessionPlan } from '../components/StudyLists';
import { StudyStatsView } from '../components/StudyStatsView';

type Tab = 'plan' | 'timer' | 'logs' | 'stats';

/** E11: plan study, focus with Pomodoro, keep a log and see statistics. */
export function StudySessionsPage() {
  const [tab, setTab] = useState<Tab>('plan');
  return (
    <div>
      <PageHeader title="Study sessions" description="Plan focused study around your lectures, use the Pomodoro timer and compare planned with actual hours." />
      <Tabs value={tab} onChange={setTab} tabs={[{ value: 'plan', label: 'Plan' }, { value: 'timer', label: 'Timer' }, { value: 'logs', label: 'Log' }, { value: 'stats', label: 'Statistics' }]} />
      {tab === 'plan' && <SessionPlan onStartTimer={() => setTab('timer')} />}
      {tab === 'timer' && <PomodoroTimer />}
      {tab === 'logs' && <LogList />}
      {tab === 'stats' && <StudyStatsView />}
    </div>
  );
}
