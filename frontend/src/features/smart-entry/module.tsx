import { Wand2 } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { SmartEntryPage } from './pages/SmartEntryPage';

/** E08 Smart expense entry - natural language, voice and receipt photos. */
const smartEntryModule: FeatureModule = {
  id: 'smart-entry',
  routes: [{ path: 'smart-entry', element: <SmartEntryPage /> }],
  nav: [{ to: '/smart-entry', label: 'Smart entry', icon: Wand2, order: 105, section: 'finance' }],
};

export default smartEntryModule;
