import { Users } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { GroupsPage } from './pages/GroupsPage';
import { GroupDetailPage } from './pages/GroupDetailPage';

/** E06 Finance - shared expenses with roommates. */
const sharedModule: FeatureModule = {
  id: 'shared',
  routes: [
    { path: 'groups', element: <GroupsPage /> },
    { path: 'groups/:id', element: <GroupDetailPage /> },
  ],
  nav: [{ to: '/groups', label: 'Shared', description: 'Split expenses with friends', icon: Users, order: 150, section: 'finance' }],
};

export default sharedModule;
