import { ShieldCheck } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { lazyPage } from '@/app/lazyPage';

/** E29-03 Export and deletion of the user's data. */
const accountModule: FeatureModule = {
  id: 'account',
  routes: [{ path: 'your-data', element: lazyPage(() => import('./YourDataPage'), 'YourDataPage') }],
  nav: [{ to: '/your-data', label: 'Your data', description: 'Download a copy or delete your account', icon: ShieldCheck, order: 896, section: 'account' }],
};

export default accountModule;
