import { Timer } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { StudySessionsPage } from './pages/StudySessionsPage';
import { ModuleStudyTab } from './components/StudyLists';
import { StudyWeekWidget } from './widgets/StudyWeekWidget';

/** E11 Study - planned sessions, Pomodoro timer, study log and statistics. */
const studySessionsModule: FeatureModule = {
  id: 'study-sessions',
  routes: [{ path: 'study-sessions', element: <StudySessionsPage /> }],
  nav: [{ to: '/study-sessions', label: 'Study sessions', description: 'Log study time and see your week', icon: Timer, order: 220, section: 'study' }],
  dashboardWidgets: [{ id: 'study-week', order: 25, component: StudyWeekWidget }],
  slots: { 'study.module.tabs': [{ id: 'study-log', label: 'Study log', order: 20, component: ModuleStudyTab }] },
};

export default studySessionsModule;
