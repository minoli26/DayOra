import { Target } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { GoalsPage } from './pages/GoalsPage';
import { GoalsWidget } from './widgets/GoalsWidget';

/** E05 Finance - savings goals. */
const savingsModule: FeatureModule = {
  id: 'savings',
  routes: [{ path: 'goals', element: <GoalsPage /> }],
  nav: [{ to: '/goals', label: 'Goals', description: 'Save towards things that matter', icon: Target, order: 140, section: 'finance' }],
  dashboardWidgets: [{ id: 'goals', order: 40, component: GoalsWidget }],
};

export default savingsModule;
