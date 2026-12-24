import { Wand2 } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { lazyPage } from '@/app/lazyPage';

/**
 * E08 Smart expense entry - natural language, voice and receipt photos.
 * Listed under Money so it is easy to find, and opened from the Smart entry buttons on Transactions and Bills.
 */
const smartEntryModule: FeatureModule = {
  id: 'smart-entry',
  routes: [{ path: 'smart-entry', element: lazyPage(() => import('./pages/SmartEntryPage'), 'SmartEntryPage') }],
  nav: [{ to: '/smart-entry', label: 'Smart entry', description: 'Type, say or photograph a spend', icon: Wand2, order: 101, section: 'finance' }],
};

export default smartEntryModule;
