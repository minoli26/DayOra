import { Bot } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { lazyPage } from '@/app/lazyPage';

/** E27 conversational AI assistant. */
const assistantModule: FeatureModule = {
  id: 'assistant',
  routes: [{ path: 'assistant', element: lazyPage(() => import('./pages/AssistantPage'), 'AssistantPage') }],
  nav: [{ to: '/assistant', label: 'Assistant', description: 'Ask about your money, time and studies', icon: Bot, order: 9, section: 'main' }],
};

export default assistantModule;
