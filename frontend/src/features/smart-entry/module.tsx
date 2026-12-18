import type { FeatureModule } from '@/app/registry';
import { SmartEntryPage } from './pages/SmartEntryPage';

/**
 * E08 Smart expense entry - natural language, voice and receipt photos.
 * Opened from the Smart entry button on Transactions, so it has no sidebar link of its own.
 */
const smartEntryModule: FeatureModule = {
  id: 'smart-entry',
  routes: [{ path: 'smart-entry', element: <SmartEntryPage /> }],
};

export default smartEntryModule;
