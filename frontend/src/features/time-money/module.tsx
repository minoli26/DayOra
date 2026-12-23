import { Scale } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { TimeMoneyPage } from './pages/TimeMoneyPage';

/** E25 time-money correlation engine. */
const timeMoneyModule: FeatureModule = {
  id: 'time-money',
  routes: [{ path: 'time-money', element: <TimeMoneyPage /> }],
  nav: [{ to: '/time-money', label: 'Time & money', description: 'How busy weeks change your spending', icon: Scale, order: 7, section: 'main' }],
};

export default timeMoneyModule;
