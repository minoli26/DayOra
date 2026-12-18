import { LineChart } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { ProgressPage } from './pages/ProgressPage';
import { GpaWidget } from './widgets/GpaWidget';

/** E14 Study - module progress, GPA calculator and predicted GPA. */
const progressModule: FeatureModule = {
  id: 'progress',
  routes: [{ path: 'progress', element: <ProgressPage /> }],
  nav: [{ to: '/progress', label: 'Progress & GPA', description: 'Marks, grades and your GPA trend', icon: LineChart, order: 240, section: 'study' }],
  dashboardWidgets: [{ id: 'gpa', order: 60, component: GpaWidget }],
};

export default progressModule;
