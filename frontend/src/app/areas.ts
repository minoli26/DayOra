import { BookOpen, Briefcase, Sprout, Wallet, type LucideIcon } from 'lucide-react';
import { useAuthStore } from '@/stores/authStore';

/** Area codes as stored on the user's profile. */
export type AreaCode = 'STUDY' | 'WORK' | 'PERSONAL' | 'MONEY';
/** The sidebar section each area's pages use (NavItem.section). */
export type AreaSection = 'study' | 'work' | 'personal' | 'finance';

export interface Area {
  code: AreaCode;
  section: AreaSection;
  /** URL part of the area's hub page: /area/<slug> */
  slug: 'study' | 'work' | 'personal' | 'money';
  label: string;
  tagline: string;
  icon: LucideIcon;
  /** Tailwind classes for the coloured icon tile and hub header. */
  tile: string;
  hero: string;
}

/**
 * The four big parts of DayOra. Users switch them on or off (onboarding, Settings), so a working person who
 * doesn't study never sees academic pages, and someone doing an external degree can turn Study on later.
 */
export const AREAS: Area[] = [
  {
    code: 'MONEY', section: 'finance', slug: 'money', label: 'Money', icon: Wallet,
    tagline: 'Spending, budgets, bills and savings goals.',
    tile: 'bg-teal-500/15 text-teal-600 dark:text-teal-300', hero: 'from-teal-700 to-emerald-700',
  },
  {
    code: 'STUDY', section: 'study', slug: 'study', label: 'Study', icon: BookOpen,
    tagline: 'Modules, classes, assignments, exams and revision.',
    tile: 'bg-indigo-500/15 text-indigo-600 dark:text-indigo-300', hero: 'from-indigo-600 to-violet-600',
  },
  {
    code: 'WORK', section: 'work', slug: 'work', label: 'Work', icon: Briefcase,
    tagline: 'Tasks, projects, meetings, shifts and time tracking.',
    tile: 'bg-amber-500/15 text-amber-600 dark:text-amber-300', hero: 'from-orange-700 to-amber-800',
  },
  {
    code: 'PERSONAL', section: 'personal', slug: 'personal', label: 'Personal', icon: Sprout,
    tagline: 'To-dos, routines, habits and your shopping list.',
    tile: 'bg-rose-500/15 text-rose-600 dark:text-rose-300', hero: 'from-rose-700 to-pink-700',
  },
];

export const ALL_AREA_CODES: AreaCode[] = AREAS.map((a) => a.code);

export const areaPath = (a: Pick<Area, 'slug'>) => `/area/${a.slug}`;
export const areaBySlug = (slug?: string) => AREAS.find((a) => a.slug === slug);
export const areaBySection = (section?: string) => AREAS.find((a) => a.section === section);

/** Areas switched on, in display order. Missing or empty means everything (older accounts). */
export function enabledAreas(codes?: readonly AreaCode[] | null): Area[] {
  if (!codes || codes.length === 0) return AREAS;
  return AREAS.filter((a) => codes.includes(a.code));
}

/** Starting areas suggested from "I am a student / working / both". */
export function defaultAreasFor(userType?: 'STUDENT' | 'WORKER' | 'BOTH' | null): AreaCode[] {
  if (userType === 'STUDENT') return ['MONEY', 'STUDY', 'PERSONAL'];
  if (userType === 'WORKER') return ['MONEY', 'WORK', 'PERSONAL'];
  return ALL_AREA_CODES;
}

/** The current user's areas. */
export function useEnabledAreas(): Area[] {
  const codes = useAuthStore((s) => s.user?.profile?.areas);
  return enabledAreas(codes);
}
