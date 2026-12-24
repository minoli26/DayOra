import { ListChecks, ListPlus, Repeat, ShoppingCart, Sprout } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { useListNav } from './lists';
import { TodayPersonalWidget } from './widgets/TodayPersonalWidget';
import { lazyPage } from '@/app/lazyPage';

/** E17 Personal - to-dos, routines, habits, the shopping list and the user's own lists. */
const personalModule: FeatureModule = {
  id: 'personal',
  routes: [
    { path: 'todos', element: lazyPage(() => import('./pages/PersonalTasksPage'), 'PersonalTasksPage') },
    { path: 'routines', element: lazyPage(() => import('./pages/RoutinesPage'), 'RoutinesPage') },
    { path: 'habits', element: lazyPage(() => import('./pages/HabitsPage'), 'HabitsPage') },
    { path: 'shopping', element: lazyPage(() => import('./pages/ShoppingPage'), 'ShoppingPage') },
    { path: 'lists', element: lazyPage(() => import('./pages/ListsPage'), 'ListsPage') },
    { path: 'lists/:id', element: lazyPage(() => import('./pages/ListPage'), 'ListPage') },
  ],
  nav: [
    { to: '/todos', label: 'To-dos', description: 'Personal tasks for today and this week', icon: ListChecks, order: 400, section: 'personal' },
    { to: '/routines', label: 'Routines', description: 'Daily step-by-step checklists', icon: Repeat, order: 410, section: 'personal' },
    { to: '/habits', label: 'Habits', description: 'Check-ins, streaks and a 12-week grid', icon: Sprout, order: 420, section: 'personal' },
    { to: '/shopping', label: 'Shopping list', description: 'Things to buy, saved as expenses when bought', icon: ShoppingCart, order: 430, section: 'personal' },
    { to: '/lists', label: 'My lists', description: 'Make your own lists: books to read, packing, gift ideas...', icon: ListPlus, order: 490, section: 'personal', end: true },
  ],
  // each list the user makes gets its own link under Personal
  useNav: useListNav,
  dashboardWidgets: [{ id: 'personal-today', order: 50, component: TodayPersonalWidget }],
};

export default personalModule;
