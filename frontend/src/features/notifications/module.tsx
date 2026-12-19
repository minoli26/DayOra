import { AlarmClock, Bell } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { AlarmRinger } from './components/AlarmRinger';
import { ItemReminders } from './components/ItemReminders';
import { LiveProvider } from './components/LiveProvider';
import { NotificationBell } from './components/NotificationBell';
import { ClockPage } from './pages/ClockPage';
import { NotificationsPage } from './pages/NotificationsPage';

/** E19 Clock, alarms, reminders and notifications. */
const notificationsModule: FeatureModule = {
  id: 'notifications',
  routes: [
    { path: 'notifications', element: <NotificationsPage /> },
    { path: 'clock', element: <ClockPage /> },
  ],
  nav: [
    { to: '/clock', label: 'Clock', description: 'Alarms that wake you up or start an activity', icon: AlarmClock, order: 6, section: 'main' },
    { to: '/notifications', label: 'Notifications', description: 'Alerts, quiet hours and push settings', icon: Bell, order: 890, section: 'account' },
  ],
  headerItems: [{ id: 'notifications', order: 10, component: NotificationBell }],
  providers: [LiveProvider, AlarmRinger],
  slots: { 'calendar.item': [{ id: 'reminders', label: 'Reminders', order: 10, component: ItemReminders }] },
};

export default notificationsModule;
