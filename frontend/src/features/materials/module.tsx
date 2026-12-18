import { FolderOpen } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { MaterialsPage } from './pages/MaterialsPage';
import { ModuleMaterialsTab } from './components/MaterialsView';

/** E12 Study - lecture materials. */
const materialsModule: FeatureModule = {
  id: 'materials',
  routes: [{ path: 'materials', element: <MaterialsPage /> }],
  nav: [{ to: '/materials', label: 'Materials', description: 'Lecture notes and files per module', icon: FolderOpen, order: 225, section: 'study' }],
  slots: { 'study.module.tabs': [{ id: 'materials', label: 'Materials', order: 30, component: ModuleMaterialsTab }] },
};

export default materialsModule;
