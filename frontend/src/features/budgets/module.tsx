import { PiggyBank } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { BudgetsPage } from './pages/BudgetsPage';
import { BudgetsWidget } from './widgets/BudgetsWidget';
import { NotificationBell } from './components/NotificationBell';

/** E03 Finance - budgets and alerts. */
const budgetsModule: FeatureModule = {
  id: 'budgets',
  routes: [{ path: 'budgets', element: <BudgetsPage /> }],
  nav: [{ to: '/budgets', label: 'Budgets', description: 'Monthly limits per category with alerts', icon: PiggyBank, order: 120, mobile: true, section: 'finance' }],
  dashboardWidgets: [{ id: 'budgets', order: 20, component: BudgetsWidget }],
  headerItems: [{ id: 'notifications', order: 10, component: NotificationBell }],
};

export default budgetsModule;
