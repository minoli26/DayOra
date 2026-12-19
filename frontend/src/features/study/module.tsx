import { BookOpen, CalendarDays } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { ModulesPage } from './pages/ModulesPage';
import { ModuleDetailPage } from './pages/ModuleDetailPage';
import { TimetablePage } from './pages/TimetablePage';
import { TodayClassesWidget } from './widgets/TodayClassesWidget';

/** E09 Study - semesters, modules, lecture timetable and module details. */
const studyModule: FeatureModule = {
  id: 'study',
  routes: [
    { path: 'study', element: <ModulesPage /> },
    { path: 'study/modules/:id', element: <ModuleDetailPage /> },
    { path: 'timetable', element: <TimetablePage /> },
  ],
  nav: [
    { to: '/study', label: 'Modules', description: 'Your semesters and modules', icon: BookOpen, order: 200, section: 'study' },
    { to: '/timetable', label: 'Timetable', description: 'Weekly classes and lectures', icon: CalendarDays, order: 205, section: 'study' },
  ],
  dashboardWidgets: [{ id: 'today-classes', order: 15, areaOnly: true, component: TodayClassesWidget }],
};

export default studyModule;
