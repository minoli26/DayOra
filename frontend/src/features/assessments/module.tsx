import { ClipboardList } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { ModuleAssessmentsTab } from './components/AssessmentLists';
import { DeadlinesWidget } from './widgets/DeadlinesWidget';
import { lazyPage } from '@/app/lazyPage';

/** E10 Study - assignments, exams, countdowns and checklists. */
const assessmentsModule: FeatureModule = {
  id: 'assessments',
  routes: [{ path: 'assignments', element: lazyPage(() => import('./pages/AssignmentsPage'), 'AssignmentsPage') }],
  nav: [{ to: '/assignments', label: 'Assignments', description: 'Coursework and exams with due dates and marks', icon: ClipboardList, order: 210, section: 'study' }],
  dashboardWidgets: [{ id: 'deadlines', order: 12, areaOnly: true, component: DeadlinesWidget }],
  slots: { 'study.module.tabs': [{ id: 'assessments', label: 'Assignments & exams', order: 10, component: ModuleAssessmentsTab }] },
};

export default assessmentsModule;
