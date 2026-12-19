import { CalendarClock } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { BillsPage } from './pages/BillsPage';
import { UpcomingBillsWidget } from './widgets/UpcomingBillsWidget';

/** E04 Finance - recurring payments and income. */
const recurringModule: FeatureModule = {
  id: 'recurring',
  routes: [{ path: 'bills', element: <BillsPage /> }],
  nav: [{ to: '/bills', label: 'Bills', description: 'Recurring payments and reminders', icon: CalendarClock, order: 130, mobile: true, section: 'finance' }],
  dashboardWidgets: [{ id: 'upcoming-bills', order: 30, areaOnly: true, component: UpcomingBillsWidget }],
};

export default recurringModule;
