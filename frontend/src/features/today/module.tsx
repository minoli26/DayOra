import type { FeatureModule } from '@/app/registry';
import { PrioritiesWidget } from './widgets/PrioritiesWidget';
import { SmartWidget } from './widgets/SmartWidget';
import { TimelineWidget } from './widgets/TimelineWidget';
import { UpcomingWidget } from './widgets/UpcomingWidget';

/** E20 Today dashboard: timeline, top priorities, next 7 days and smart cards on the home page. */
const todayModule: FeatureModule = {
  id: 'today',
  dashboardWidgets: [
    { id: 'smart', order: 1, span: 3, section: 'main', component: SmartWidget },
    { id: 'timeline', order: 2, span: 2, section: 'main', component: TimelineWidget },
    { id: 'priorities', order: 3, section: 'main', component: PrioritiesWidget },
    { id: 'upcoming', order: 11, section: 'main', component: UpcomingWidget },
  ],
};

export default todayModule;
