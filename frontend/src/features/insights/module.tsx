import { Lightbulb } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { InsightsPage } from './pages/InsightsPage';

/** E21 Smart insights: advice with reasons, a priority helper and rule switches. */
const insightsModule: FeatureModule = {
  id: 'insights',
  routes: [{ path: 'insights', element: <InsightsPage /> }],
  nav: [{ to: '/insights', label: 'Insights', description: 'Advice based on your own data', icon: Lightbulb, order: 6, section: 'main' }],
};

export default insightsModule;
