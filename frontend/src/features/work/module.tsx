import { FolderKanban, ListTodo } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { WorkTasksWidget } from './widgets/WorkTasksWidget';
import { lazyPage } from '@/app/lazyPage';

/** E15 Work - tasks, projects, Kanban board and Eisenhower matrix. */
const workModule: FeatureModule = {
  id: 'work',
  routes: [
    { path: 'tasks', element: lazyPage(() => import('./pages/TasksPage'), 'TasksPage') },
    { path: 'projects', element: lazyPage(() => import('./pages/ProjectsPage'), 'ProjectsPage') },
  ],
  nav: [
    { to: '/tasks', label: 'Tasks', description: 'List, board and priority matrix', icon: ListTodo, order: 300, section: 'work' },
    { to: '/projects', label: 'Projects', description: 'Group tasks and track progress', icon: FolderKanban, order: 310, section: 'work' },
  ],
  dashboardWidgets: [{ id: 'work-tasks', order: 40, areaOnly: true, component: WorkTasksWidget }],
};

export default workModule;
