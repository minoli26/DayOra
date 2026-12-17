import { ListChecks, Repeat, ShoppingCart, Sprout } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { PersonalTasksPage } from './pages/PersonalTasksPage';
import { RoutinesPage } from './pages/RoutinesPage';
import { HabitsPage } from './pages/HabitsPage';
import { ShoppingPage } from './pages/ShoppingPage';
import { TodayPersonalWidget } from './widgets/TodayPersonalWidget';

/** E17 Personal - to-dos, routines, habits and the shopping list. */
const personalModule: FeatureModule = {
  id: 'personal',
  routes: [
    { path: 'todos', element: <PersonalTasksPage /> },
    { path: 'routines', element: <RoutinesPage /> },
    { path: 'habits', element: <HabitsPage /> },
    { path: 'shopping', element: <ShoppingPage /> },
  ],
  nav: [
    { to: '/todos', label: 'To-dos', icon: ListChecks, order: 400, section: 'personal' },
    { to: '/routines', label: 'Routines', icon: Repeat, order: 410, section: 'personal' },
    { to: '/habits', label: 'Habits', icon: Sprout, order: 420, section: 'personal' },
    { to: '/shopping', label: 'Shopping list', icon: ShoppingCart, order: 430, section: 'personal' },
  ],
  dashboardWidgets: [{ id: 'personal-today', order: 50, component: TodayPersonalWidget }],
};

export default personalModule;
