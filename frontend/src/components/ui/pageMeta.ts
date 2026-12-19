import { createContext, useContext } from 'react';
import type { LucideIcon } from 'lucide-react';

/** Colour of a page header: the same colour as its area in the menu. */
export type PageTone = 'main' | 'study' | 'work' | 'personal' | 'finance' | 'account';

export interface PageMeta {
  icon?: LucideIcon;
  tone: PageTone;
  /** Name of the area, shown above the title. */
  area?: string;
}

/** Filled in by the app layout from the menu, so every page header gets its icon and colour without any extra work. */
export const PageMetaContext = createContext<PageMeta>({ tone: 'main' });
export const usePageMeta = () => useContext(PageMetaContext);
