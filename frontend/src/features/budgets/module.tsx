import { PiggyBank } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { BudgetsPage } from './pages/BudgetsPage';
import { BudgetsWidget } from './widgets/BudgetsWidget';

/** E03 Finance - budgets and alerts. */
const budgetsModule: FeatureModule = {
  id: 'budgets',
  routes: [{ path: 'budgets', element: <BudgetsPage /> }],
  nav: [{ to: '/budgets', label: 'Budgets', description: 'Monthly limits per category with alerts', icon: PiggyBank, order: 120, mobile: true, section: 'finance' }],
  dashboardWidgets: [{ id: 'budgets', order: 20, component: BudgetsWidget }],
};

export default budgetsModule;
