import { Users } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { lazyPage } from '@/app/lazyPage';

/** E06 Finance - shared expenses with roommates. */
const sharedModule: FeatureModule = {
  id: 'shared',
  routes: [
    { path: 'groups', element: lazyPage(() => import('./pages/GroupsPage'), 'GroupsPage') },
    { path: 'groups/:id', element: lazyPage(() => import('./pages/GroupDetailPage'), 'GroupDetailPage') },
  ],
  nav: [{ to: '/groups', label: 'Shared', description: 'Split expenses with friends', icon: Users, order: 150, section: 'finance' }],
};

export default sharedModule;
