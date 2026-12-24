import { ShieldCheck } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { ExpenseNotice } from './components/ExpenseNotice';
import { lazyPage } from '@/app/lazyPage';

/** E22 Safe-to-spend and cash-flow forecast. */
const safeToSpendModule: FeatureModule = {
  id: 'safe-to-spend',
  routes: [{ path: 'safe-to-spend', element: lazyPage(() => import('./pages/SafeToSpendPage'), 'SafeToSpendPage') }],
  nav: [{ to: '/safe-to-spend', label: 'Safe to spend', description: 'Daily limit and balance forecast', icon: ShieldCheck, order: 105, section: 'finance' }],
  providers: [ExpenseNotice],
};

export default safeToSpendModule;
