import { CalendarClock } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { UpcomingBillsWidget } from './widgets/UpcomingBillsWidget';
import { lazyPage } from '@/app/lazyPage';

/** E04 Finance - recurring payments and income. */
const recurringModule: FeatureModule = {
  id: 'recurring',
  routes: [{ path: 'bills', element: lazyPage(() => import('./pages/BillsPage'), 'BillsPage') }],
  nav: [{ to: '/bills', label: 'Bills', description: 'Recurring payments and reminders', icon: CalendarClock, order: 130, mobile: true, section: 'finance' }],
  dashboardWidgets: [{ id: 'upcoming-bills', order: 30, areaOnly: true, component: UpcomingBillsWidget }],
};

export default recurringModule;
