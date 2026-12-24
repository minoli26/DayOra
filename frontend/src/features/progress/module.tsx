import { LineChart } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { GpaWidget } from './widgets/GpaWidget';
import { lazyPage } from '@/app/lazyPage';

/** E14 Study - module progress, GPA calculator and predicted GPA. */
const progressModule: FeatureModule = {
  id: 'progress',
  routes: [{ path: 'progress', element: lazyPage(() => import('./pages/ProgressPage'), 'ProgressPage') }],
  nav: [{ to: '/progress', label: 'Progress & GPA', description: 'Marks, grades and your GPA trend', icon: LineChart, order: 240, section: 'study' }],
  dashboardWidgets: [{ id: 'gpa', order: 60, component: GpaWidget }],
};

export default progressModule;
