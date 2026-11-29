import { Circle } from 'lucide-react';
import { CATEGORY_ICONS } from './categoryIcons';


export function CategoryIcon({ name, color, size = 'md' }: { name?: string | null; color?: string | null; size?: 'sm' | 'md' | 'lg' }) {
  const Icon = (name && CATEGORY_ICONS[name]) || Circle;
  const box = { sm: 'h-7 w-7', md: 'h-9 w-9', lg: 'h-11 w-11' }[size];
  const icon = { sm: 'h-3.5 w-3.5', md: 'h-4 w-4', lg: 'h-5 w-5' }[size];
  return (
    <span
      className={`inline-flex shrink-0 items-center justify-center rounded-xl ${box}`}
      style={{ backgroundColor: `${color ?? '#64748b'}1f`, color: color ?? '#64748b' }}
      aria-hidden
    >
      <Icon className={icon} />
    </span>
  );
}
