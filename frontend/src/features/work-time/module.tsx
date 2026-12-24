import { CalendarClock, Gauge, Timer } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { WorkloadWidget } from './widgets/WorkloadWidget';
import { lazyPage } from '@/app/lazyPage';

/** E16 Work - meetings, shifts, time logging, estimates and the combined workload view. */
const workTimeModule: FeatureModule = {
  id: 'work-time',
  routes: [
    { path: 'schedule', element: lazyPage(() => import('./pages/SchedulePage'), 'SchedulePage') },
    { path: 'time', element: lazyPage(() => import('./pages/TimePage'), 'TimePage') },
    { path: 'workload', element: lazyPage(() => import('./pages/WorkloadPage'), 'WorkloadPage') },
  ],
  nav: [
    { to: '/schedule', label: 'Schedule', description: 'Meetings and shifts in one week view', icon: CalendarClock, order: 320, section: 'work' },
    { to: '/time', label: 'Time tracking', description: 'Timer and time entries per task', icon: Timer, order: 330, section: 'work' },
    { to: '/workload', label: 'Workload', description: 'Hours across study, work and personal life', icon: Gauge, order: 340, section: 'main' },
  ],
  dashboardWidgets: [{ id: 'workload', order: 45, section: 'main', component: WorkloadWidget }],
};

export default workTimeModule;
