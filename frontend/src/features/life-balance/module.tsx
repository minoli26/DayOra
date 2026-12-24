import { Gauge } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { lazyPage } from '@/app/lazyPage';

/** E26 Life Balance Score. */
const lifeBalanceModule: FeatureModule = {
  id: 'life-balance',
  routes: [{ path: 'life-balance', element: lazyPage(() => import('./pages/LifeBalancePage'), 'LifeBalancePage') }],
  nav: [{ to: '/life-balance', label: 'Life balance', description: 'One weekly score across money, work, study and rest', icon: Gauge, order: 8, section: 'main' }],
};

export default lifeBalanceModule;
