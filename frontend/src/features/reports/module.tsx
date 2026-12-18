import { BarChart3 } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { ReportsPage } from './pages/ReportsPage';

/** E07 Finance - reports & analytics. */
const reportsModule: FeatureModule = {
  id: 'reports',
  routes: [{ path: 'reports', element: <ReportsPage /> }],
  nav: [{ to: '/reports', label: 'Reports', description: 'Charts of income and spending', icon: BarChart3, order: 160, section: 'finance' }],
};

export default reportsModule;
