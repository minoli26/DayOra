import { CalendarRange } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { PlannerPage } from './pages/PlannerPage';

/** E24 Study - automatic study scheduler. */
const plannerModule: FeatureModule = {
  id: 'planner',
  routes: [{ path: 'planner', element: <PlannerPage /> }],
  nav: [{ to: '/planner', label: 'Study planner', description: 'Automatic study plan from your deadlines', icon: CalendarRange, order: 215, section: 'study' }],
};

export default plannerModule;
