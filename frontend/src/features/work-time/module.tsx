import { CalendarClock, Gauge, Timer } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { SchedulePage } from './pages/SchedulePage';
import { TimePage } from './pages/TimePage';
import { WorkloadPage } from './pages/WorkloadPage';
import { WorkloadWidget } from './widgets/WorkloadWidget';

/** E16 Work - meetings, shifts, time logging, estimates and the combined workload view. */
const workTimeModule: FeatureModule = {
  id: 'work-time',
  routes: [
    { path: 'schedule', element: <SchedulePage /> },
    { path: 'time', element: <TimePage /> },
    { path: 'workload', element: <WorkloadPage /> },
  ],
  nav: [
    { to: '/schedule', label: 'Schedule', icon: CalendarClock, order: 320, section: 'work' },
    { to: '/time', label: 'Time tracking', icon: Timer, order: 330, section: 'work' },
    { to: '/workload', label: 'Workload', icon: Gauge, order: 340, section: 'work' },
  ],
  dashboardWidgets: [{ id: 'workload', order: 45, component: WorkloadWidget }],
};

export default workTimeModule;
