import { PiggyBank } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { BudgetsWidget } from './widgets/BudgetsWidget';
import { lazyPage } from '@/app/lazyPage';

/** E03 Finance - budgets and alerts. */
const budgetsModule: FeatureModule = {
  id: 'budgets',
  routes: [{ path: 'budgets', element: lazyPage(() => import('./pages/BudgetsPage'), 'BudgetsPage') }],
  nav: [{ to: '/budgets', label: 'Budgets', description: 'Monthly limits per category with alerts', icon: PiggyBank, order: 120, mobile: true, section: 'finance' }],
  dashboardWidgets: [{ id: 'budgets', order: 20, component: BudgetsWidget }],
};

export default budgetsModule;
