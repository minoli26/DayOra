import { BarChart3 } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { lazyPage } from '@/app/lazyPage';

/** E07 Finance - reports & analytics. */
const reportsModule: FeatureModule = {
  id: 'reports',
  routes: [{ path: 'reports', element: lazyPage(() => import('./pages/ReportsPage'), 'ReportsPage') }],
  nav: [{ to: '/reports', label: 'Reports', description: 'Charts of income and spending', icon: BarChart3, order: 160, section: 'finance' }],
};

export default reportsModule;
