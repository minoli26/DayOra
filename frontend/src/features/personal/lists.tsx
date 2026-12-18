import {
  Book, Briefcase, Dumbbell, Film, Gift, Heart, Home, Lightbulb, List, Music, Plane, Star, Utensils,
  type LucideIcon,
} from 'lucide-react';
import { useQuery } from '@tanstack/react-query';
import type { NavItem } from '@/app/registry';
import { useAuthStore } from '@/stores/authStore';
import { personalApi } from './api';

/** Icons a user can pick for their own list (stored by key). */
export const LIST_ICONS: Record<string, { icon: LucideIcon; label: string }> = {
  list: { icon: List, label: 'List' },
  book: { icon: Book, label: 'Books' },
  film: { icon: Film, label: 'Films' },
  music: { icon: Music, label: 'Music' },
  plane: { icon: Plane, label: 'Travel' },
  gift: { icon: Gift, label: 'Gifts' },
  utensils: { icon: Utensils, label: 'Food' },
  dumbbell: { icon: Dumbbell, label: 'Fitness' },
  home: { icon: Home, label: 'Home' },
  heart: { icon: Heart, label: 'Health' },
  lightbulb: { icon: Lightbulb, label: 'Ideas' },
  briefcase: { icon: Briefcase, label: 'Work' },
  star: { icon: Star, label: 'Other' },
};

export const listIcon = (key: string) => LIST_ICONS[key]?.icon ?? List;

export const listsKey = ['personal', 'lists'] as const;

/** The user's own lists as sidebar links under Personal (after the built-in pages). */
export function useListNav(): NavItem[] {
  const loggedIn = useAuthStore((s) => Boolean(s.accessToken));
  const { data } = useQuery({ queryKey: listsKey, queryFn: personalApi.lists, enabled: loggedIn, staleTime: 60_000 });
  return (data ?? []).map((l, i) => ({
    to: `/lists/${l.id}`,
    label: l.name,
    description: l.openCount === 0 ? 'Nothing open' : `${l.openCount} still to do`,
    icon: listIcon(l.icon),
    order: 500 + i,
    section: 'personal' as const,
  }));
}
