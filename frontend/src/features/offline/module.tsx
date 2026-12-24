import { Smartphone } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { OfflineProvider } from './components/OfflineProvider';
import { SyncStatus } from './components/SyncStatus';
import { lazyPage } from '@/app/lazyPage';

/** E28 Installable app, offline expense entry and background sync. */
const offlineModule: FeatureModule = {
  id: 'offline',
  routes: [{ path: 'offline', element: lazyPage(() => import('./pages/OfflinePage'), 'OfflinePage') }],
  nav: [{ to: '/offline', label: 'App and offline', description: 'Install the app and see unsent entries', icon: Smartphone, order: 895, section: 'account' }],
  headerItems: [{ id: 'sync-status', order: 5, component: SyncStatus }],
  providers: [OfflineProvider],
};

export default offlineModule;
