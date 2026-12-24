import { FolderOpen } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { ModuleMaterialsTab } from './components/MaterialsView';
import { lazyPage } from '@/app/lazyPage';

/** E12 Study - lecture materials. */
const materialsModule: FeatureModule = {
  id: 'materials',
  routes: [{ path: 'materials', element: lazyPage(() => import('./pages/MaterialsPage'), 'MaterialsPage') }],
  nav: [{ to: '/materials', label: 'Materials', description: 'Lecture notes and files per module', icon: FolderOpen, order: 225, section: 'study' }],
  slots: { 'study.module.tabs': [{ id: 'materials', label: 'Materials', order: 30, component: ModuleMaterialsTab }] },
};

export default materialsModule;
