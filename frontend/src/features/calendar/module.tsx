import { CalendarDays } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { lazyPage } from '@/app/lazyPage';

/** E18 Unified calendar. */
const calendarModule: FeatureModule = {
  id: 'calendar',
  routes: [{ path: 'calendar', element: lazyPage(() => import('./pages/CalendarPage'), 'CalendarPage') }],
  nav: [{ to: '/calendar', label: 'Calendar', description: 'Everything on one timeline', icon: CalendarDays, order: 5, section: 'main' }],
};

export default calendarModule;
