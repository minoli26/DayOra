import { FolderKanban, ListTodo } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { TasksPage } from './pages/TasksPage';
import { ProjectsPage } from './pages/ProjectsPage';
import { WorkTasksWidget } from './widgets/WorkTasksWidget';

/** E15 Work - tasks, projects, Kanban board and Eisenhower matrix. */
const workModule: FeatureModule = {
  id: 'work',
  routes: [
    { path: 'tasks', element: <TasksPage /> },
    { path: 'projects', element: <ProjectsPage /> },
  ],
  nav: [
    { to: '/tasks', label: 'Tasks', description: 'List, board and priority matrix', icon: ListTodo, order: 300, section: 'work' },
    { to: '/projects', label: 'Projects', description: 'Group tasks and track progress', icon: FolderKanban, order: 310, section: 'work' },
  ],
  dashboardWidgets: [{ id: 'work-tasks', order: 40, areaOnly: true, component: WorkTasksWidget }],
};

export default workModule;
