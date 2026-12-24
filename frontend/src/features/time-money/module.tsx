import { Scale } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { lazyPage } from '@/app/lazyPage';

/** E25 time-money correlation engine. */
const timeMoneyModule: FeatureModule = {
  id: 'time-money',
  routes: [{ path: 'time-money', element: lazyPage(() => import('./pages/TimeMoneyPage'), 'TimeMoneyPage') }],
  nav: [{ to: '/time-money', label: 'Time & money', description: 'How busy weeks change your spending', icon: Scale, order: 7, section: 'main' }],
};

export default timeMoneyModule;
