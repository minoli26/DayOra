import type { ComponentType, ReactNode } from 'react';
import type { LucideIcon } from 'lucide-react';
import type { RouteObject } from 'react-router-dom';

export interface NavItem {
  to: string;
  label: string;
  icon: LucideIcon;
  /** Lower comes first. */
  order: number;
  /** Shown in the mobile bottom bar (max 4 items are shown there). */
  mobile?: boolean;
  section?: 'main' | 'study' | 'work' | 'personal' | 'finance' | 'account';
}

/** Sidebar groups, in display order. */
export const SECTIONS: { key: NonNullable<NavItem['section']>; label: string }[] = [
  { key: 'main', label: '' },
  { key: 'study', label: 'Study' },
  { key: 'work', label: 'Work' },
  { key: 'personal', label: 'Personal' },
  { key: 'finance', label: 'Money' },
  { key: 'account', label: 'Account' },
];

export interface DashboardWidget {
  id: string;
  order: number;
  /** Grid width on large screens. */
  span?: 1 | 2 | 3;
  component: ComponentType;
}

/** Props passed to slot components. */
export interface SlotProps {
  moduleId: string;
}

/**
 * A component another feature can place inside a page it does not own, e.g. a tab on the module detail page
 * ('study.module.tabs'). Lets epics extend each other without editing shared files.
 */
export interface SlotItem {
  id: string;
  label: string;
  order: number;
  component: ComponentType<SlotProps>;
}

/**
 * A feature plugs itself into the app shell by exporting a FeatureModule as the default export of
 * `src/features/<name>/module.tsx`. The shell discovers modules automatically, so feature branches never need to
 * edit shared files (router, sidebar, dashboard) - they only add their own folder.
 */
export interface FeatureModule {
  id: string;
  /** Protected pages rendered inside the main layout. */
  routes?: RouteObject[];
  /** Public pages (login, register...). */
  publicRoutes?: RouteObject[];
  /** Protected pages without the main layout (e.g. onboarding wizard). */
  standaloneRoutes?: RouteObject[];
  nav?: NavItem[];
  dashboardWidgets?: DashboardWidget[];
  /** Small components shown in the top bar (notification bell, user menu). */
  headerItems?: { id: string; order: number; component: ComponentType }[];
  /** Wraps the whole app (outside the router), e.g. session refresh. */
  providers?: ComponentType<{ children: ReactNode }>[];
  /** Wraps protected pages (inside the router), e.g. redirect to onboarding. */
  guards?: ComponentType<{ children: ReactNode }>[];
  /** Named extension points, e.g. { 'study.module.tabs': [...] }. */
  slots?: Record<string, SlotItem[]>;
}

const found = import.meta.glob<{ default: FeatureModule }>('../features/*/module.tsx', { eager: true });

export const modules: FeatureModule[] = Object.values(found)
  .map((m) => m.default)
  .sort((a, b) => a.id.localeCompare(b.id));

export function collect<T>(pick: (m: FeatureModule) => T[] | undefined, list: FeatureModule[] = modules): T[] {
  return list.flatMap((m) => pick(m) ?? []);
}

export const navItems = (list: FeatureModule[] = modules) =>
  collect((m) => m.nav, list).sort((a, b) => a.order - b.order);

export const dashboardWidgets = (list: FeatureModule[] = modules) =>
  collect((m) => m.dashboardWidgets, list).sort((a, b) => a.order - b.order);

export const headerItems = (list: FeatureModule[] = modules) =>
  collect((m) => m.headerItems, list).sort((a, b) => a.order - b.order);

export const slotItems = (slot: string, list: FeatureModule[] = modules) =>
  collect((m) => m.slots?.[slot], list).sort((a, b) => a.order - b.order);
