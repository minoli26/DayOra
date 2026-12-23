import { Bot } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { AssistantPage } from './pages/AssistantPage';

/** E27 conversational AI assistant. */
const assistantModule: FeatureModule = {
  id: 'assistant',
  routes: [{ path: 'assistant', element: <AssistantPage /> }],
  nav: [{ to: '/assistant', label: 'Assistant', description: 'Ask about your money, time and studies', icon: Bot, order: 9, section: 'main' }],
};

export default assistantModule;
