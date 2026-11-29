import { useState } from 'react';
import { NavLink, Outlet, useLocation } from 'react-router-dom';
import { LayoutDashboard, Menu, Moon, Sparkles, Sun, Sunrise, X } from 'lucide-react';
import { cn } from '@/lib/cn';
import { headerItems, navItems, type NavItem } from './registry';
import { useThemeStore, resolveDark } from '@/stores/themeStore';

const home: NavItem = { to: '/', label: 'Today', icon: LayoutDashboard, order: 0, mobile: true, section: 'main' };

function SideLink({ item, onClick }: { item: NavItem; onClick?: () => void }) {
  const Icon = item.icon;
  return (
    <NavLink
      to={item.to}
      end={item.to === '/'}
      onClick={onClick}
      className={({ isActive }) =>
        cn(
          'group relative flex items-center gap-3 rounded-xl px-3 py-2.5 text-sm font-medium transition-all',
          isActive
            ? 'bg-gradient-to-r from-brand/15 to-brand-2/5 text-brand shadow-sm ring-1 ring-brand/15'
            : 'text-muted hover:bg-surface-2 hover:text-fg',
        )
      }
    >
      {({ isActive }) => (
        <>
          {isActive && <span className="gradient-brand absolute -left-3 top-1/2 h-6 w-1 -translate-y-1/2 rounded-r-full" aria-hidden />}
          <Icon className={cn('h-[18px] w-[18px] transition-transform group-hover:scale-110', isActive && 'text-brand')} aria-hidden />
          {item.label}
        </>
      )}
    </NavLink>
  );
}

function ThemeToggle() {
  const { theme, setTheme } = useThemeStore();
  const dark = resolveDark(theme);
  return (
    <button
      type="button"
      onClick={() => setTheme(dark ? 'light' : 'dark')}
      className="inline-flex h-10 w-10 items-center justify-center rounded-xl text-muted transition-colors hover:bg-surface-2 hover:text-fg"
      aria-label={dark ? 'Switch to light mode' : 'Switch to dark mode'}
    >
      {dark ? <Sun className="h-5 w-5" /> : <Moon className="h-5 w-5" />}
    </button>
  );
}

const SECTIONS: { key: NonNullable<NavItem['section']>; label: string }[] = [
  { key: 'main', label: '' },
  { key: 'finance', label: 'Money' },
  { key: 'account', label: 'Account' },
];

/** Responsive shell: sidebar on desktop, top bar + bottom navigation on mobile (E00-03, E28-01). */
export function AppLayout() {
  const [open, setOpen] = useState(false);
  const location = useLocation();
  const items = [home, ...navItems()];
  const mobileItems = items.filter((i) => i.mobile).slice(0, 4);
  const header = headerItems();
  const current = [...items].sort((a, b) => b.to.length - a.to.length)
    .find((i) => (i.to === '/' ? location.pathname === '/' : location.pathname.startsWith(i.to)));

  const nav = (onClick?: () => void) => (
    <nav className="flex flex-col gap-5" aria-label="Main">
      {SECTIONS.map((s) => {
        const list = items.filter((i) => (i.section ?? 'main') === s.key);
        if (list.length === 0) return null;
        return (
          <div key={s.key} className="flex flex-col gap-1">
            {s.label && <p className="mb-1 px-3 text-[11px] font-semibold uppercase tracking-[0.08em] text-muted/80">{s.label}</p>}
            {list.map((i) => <SideLink key={i.to} item={i} onClick={onClick} />)}
          </div>
        );
      })}
    </nav>
  );

  return (
    <div className="min-h-screen md:flex">
      <a href="#main" className="sr-only focus:not-sr-only focus:absolute focus:left-2 focus:top-2 focus:z-50 focus:rounded-lg focus:bg-surface focus:px-3 focus:py-2">
        Skip to content
      </a>

      <aside className="glass sticky top-0 hidden h-screen w-[264px] shrink-0 flex-col border-r px-4 py-6 md:flex">
        <Brand />
        <div className="mt-8 flex-1 overflow-y-auto pl-1">{nav()}</div>
        <div className="mt-4 rounded-2xl border border-brand/15 bg-gradient-to-br from-brand/10 via-transparent to-brand-2/10 p-4">
          <div className="flex items-center gap-2 text-sm font-semibold"><Sparkles className="h-4 w-4 text-brand" /> Smart insights</div>
          <p className="mt-1 text-xs leading-relaxed text-muted">Safe-to-spend, study planning and your Life Balance Score arrive in the next sprints.</p>
        </div>
      </aside>

      {open && (
        <div className="fixed inset-0 z-40 md:hidden">
          <div className="absolute inset-0 animate-fade-in bg-slate-950/45 backdrop-blur-sm" onClick={() => setOpen(false)} aria-hidden />
          <aside className="absolute left-0 top-0 h-full w-72 animate-fade-in overflow-y-auto bg-surface px-4 py-6 shadow-pop">
            <div className="mb-8 flex items-center justify-between">
              <Brand />
              <button type="button" onClick={() => setOpen(false)} aria-label="Close menu" className="rounded-lg p-2 hover:bg-surface-2">
                <X className="h-5 w-5" />
              </button>
            </div>
            <div className="pl-1">{nav(() => setOpen(false))}</div>
          </aside>
        </div>
      )}

      <div className="flex min-w-0 flex-1 flex-col">
        <header className="glass sticky top-0 z-30 flex h-16 items-center gap-2 border-b px-4 md:px-8">
          <button type="button" onClick={() => setOpen(true)} className="rounded-lg p-2 hover:bg-surface-2 md:hidden" aria-label="Open menu">
            <Menu className="h-5 w-5" />
          </button>
          <div className="md:hidden"><Brand compact /></div>
          {current && (
            <div className="hidden items-center gap-2 text-sm md:flex">
              <span className="text-muted">DayOra</span>
              <span className="text-muted/50">/</span>
              <span className="font-semibold">{current.label}</span>
            </div>
          )}
          <div className="ml-auto flex items-center gap-1">
            <ThemeToggle />
            {header.map(({ id, component: Item }) => <Item key={id} />)}
          </div>
        </header>

        <main id="main" key={location.pathname} className="mx-auto w-full max-w-6xl flex-1 animate-fade-in px-4 pb-28 pt-6 md:px-8 md:pb-12">
          <Outlet />
        </main>

        <nav className="glass fixed inset-x-3 bottom-3 z-30 grid rounded-2xl border p-1.5 shadow-pop md:hidden"
             style={{ gridTemplateColumns: `repeat(${mobileItems.length + 1}, minmax(0, 1fr))` }} aria-label="Bottom">
          {mobileItems.map((i) => {
            const Icon = i.icon;
            return (
              <NavLink key={i.to} to={i.to} end={i.to === '/'}
                       className={({ isActive }) => cn('flex flex-col items-center gap-0.5 rounded-xl py-1.5 text-[11px] font-semibold transition-colors',
                         isActive ? 'bg-brand/10 text-brand' : 'text-muted')}>
                <Icon className="h-5 w-5" aria-hidden />
                {i.label}
              </NavLink>
            );
          })}
          <button type="button" onClick={() => setOpen(true)} className="flex flex-col items-center gap-0.5 rounded-xl py-1.5 text-[11px] font-semibold text-muted">
            <Menu className="h-5 w-5" aria-hidden />
            More
          </button>
        </nav>
      </div>
    </div>
  );
}

export function Brand({ compact }: { compact?: boolean }) {
  return (
    <div className="flex items-center gap-2.5 px-1">
      <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-gradient-to-br from-teal-500 to-indigo-600 text-white shadow-glow">
        <Sunrise className="h-5 w-5" aria-hidden />
      </span>
      <span className={cn('font-extrabold tracking-tight', compact ? 'text-base' : 'text-xl')}>
        Day<span className="text-gradient">Ora</span>
      </span>
    </div>
  );
}
