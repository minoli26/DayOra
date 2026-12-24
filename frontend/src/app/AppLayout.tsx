import { useEffect, useMemo, useRef, useState } from 'react';
import { Link, NavLink, Outlet, useLocation } from 'react-router-dom';
import { useQueryClient } from '@tanstack/react-query';
import { ChevronDown, LayoutDashboard, Menu, Moon, SlidersHorizontal, Sun, Sunrise, X } from 'lucide-react';
import { cn } from '@/lib/cn';
import { headerItems, useNavItems, type NavItem } from './registry';
import { AREAS, areaBySection, areaBySlug, areaPath, useEnabledAreas, type Area } from './areas';
import { PageMetaContext, type PageMeta } from '@/components/ui/pageMeta';
import { api } from '@/lib/api';
import { useAuthStore, type SessionUser } from '@/stores/authStore';
import { useThemeStore, resolveDark } from '@/stores/themeStore';

const home: NavItem = { to: '/', label: 'Today', icon: LayoutDashboard, order: 0, mobile: true, section: 'main' };

const matches = (pathname: string, to: string) => (to === '/' ? pathname === '/' : pathname === to || pathname.startsWith(`${to}/`));

function SideLink({ item, onClick, nested }: { item: NavItem; onClick?: () => void; nested?: boolean }) {
  const Icon = item.icon;
  return (
    <NavLink
      to={item.to}
      end={item.end || item.to === '/'}
      onClick={onClick}
      className={({ isActive }) =>
        cn(
          'group relative flex items-center gap-3 rounded-xl text-sm font-medium transition-all',
          nested ? 'px-3 py-2' : 'px-3 py-2.5',
          isActive
            ? 'bg-gradient-to-r from-brand/15 to-brand-2/5 text-brand shadow-sm ring-1 ring-brand/15'
            : 'text-muted hover:bg-surface-2 hover:text-fg',
        )
      }
    >
      {({ isActive }) => (
        <>
          {isActive && !nested && <span className="gradient-brand absolute -left-3 top-1/2 h-6 w-1 -translate-y-1/2 rounded-r-full" aria-hidden />}
          <Icon className={cn(nested ? 'h-4 w-4' : 'h-[18px] w-[18px]', 'transition-transform group-hover:scale-110', isActive && 'text-brand')} aria-hidden />
          {item.label}
        </>
      )}
    </NavLink>
  );
}

/**
 * One area in the sidebar: the area link, plus its pages underneath. The area you are in opens by itself; the arrow
 * closes it and opens it again, and can open any other area without leaving the page.
 */
function AreaGroup({ area, pages, open, current, onToggle, onClick }: {
  area: Area; pages: NavItem[]; open: boolean; current: boolean; onToggle: () => void; onClick?: () => void;
}) {
  const Icon = area.icon;
  const location = useLocation();
  const onHub = location.pathname === areaPath(area);
  return (
    <div className="flex flex-col gap-1">
      <div className="relative">
        <Link
          to={areaPath(area)}
          onClick={onClick}
          aria-current={onHub ? 'page' : undefined}
          className={cn(
            'group relative flex items-center gap-3 rounded-xl py-2.5 pl-3 pr-11 text-sm font-semibold transition-all',
            current || open ? 'text-fg' : 'text-muted hover:bg-surface-2 hover:text-fg',
            onHub && 'bg-gradient-to-r from-brand/15 to-brand-2/5 text-brand ring-1 ring-brand/15',
          )}
        >
          {current && <span className="gradient-brand absolute -left-3 top-1/2 h-6 w-1 -translate-y-1/2 rounded-r-full" aria-hidden />}
          <span className={cn('flex h-7 w-7 items-center justify-center rounded-lg', area.tile)}>
            <Icon className="h-4 w-4" aria-hidden />
          </span>
          {area.label}
        </Link>
        <button
          type="button"
          onClick={onToggle}
          aria-expanded={open}
          aria-label={`${open ? 'Close' : 'Open'} ${area.label}`}
          className="absolute right-1 top-1/2 grid h-8 w-8 -translate-y-1/2 place-items-center rounded-lg text-muted transition-colors hover:bg-surface-2 hover:text-fg"
        >
          <ChevronDown className={cn('h-4 w-4 transition-transform', !open && '-rotate-90')} aria-hidden />
        </button>
      </div>
      {open && (
        <div className="ml-[22px] flex animate-fade-in flex-col gap-0.5 border-l border-border/70 pl-3">
          {pages.map((i) => <SideLink key={i.to} item={i} onClick={onClick} nested />)}
        </div>
      )}
    </div>
  );
}

function ThemeToggle() {
  const { theme, setTheme } = useThemeStore();
  const setUser = useAuthStore((s) => s.setUser);
  const qc = useQueryClient();
  const dark = resolveDark(theme);
  const toggle = () => {
    const next = dark ? 'light' : 'dark';
    setTheme(next);
    // the theme in the profile is applied at every start, so it has to follow this button (E01-07)
    api<SessionUser>('/api/me/profile', { method: 'PUT', body: { theme: next.toUpperCase() } })
      .then((user) => {
        setUser(user);
        qc.setQueryData(['me'], user);
      })
      .catch(() => undefined); // offline: the choice stays on this device
  };
  return (
    <button
      type="button"
      onClick={toggle}
      className="inline-flex h-10 w-10 items-center justify-center rounded-xl text-muted transition-colors hover:bg-surface-2 hover:text-fg"
      aria-label={dark ? 'Switch to light mode' : 'Switch to dark mode'}
    >
      {dark ? <Sun className="h-5 w-5" /> : <Moon className="h-5 w-5" />}
    </button>
  );
}

/**
 * Responsive shell: sidebar on desktop, top bar + bottom navigation on mobile (E00-03, E28-01).
 * The sidebar shows Today, then only the areas the user switched on (Money, Study, Work, Personal). Clicking an area
 * opens its overview page; the area you are in expands to show its pages.
 */
export function AppLayout() {
  const [open, setOpen] = useState(false);
  const location = useLocation();
  const all = useNavItems();
  const enabled = useEnabledAreas();
  const header = headerItems();
  const account = all.filter((i) => i.section === 'account');
  // Pages that cover every area (e.g. Workload) sit under Today, not inside one area.
  const common = all.filter((i) => (i.section ?? 'main') === 'main');

  const page = [home, ...all].sort((a, b) => b.to.length - a.to.length).find((i) => matches(location.pathname, i.to));
  const currentArea = location.pathname.startsWith('/area/')
    ? areaBySlug(location.pathname.split('/')[2])
    : areaBySection(page?.section);
  // A page from a switched-off area (opened by link) still shows its area so you are never lost.
  const shown = AREAS.filter((a) => enabled.includes(a) || a === currentArea);
  const meta = useMemo<PageMeta>(() => ({ icon: page?.icon, tone: page?.section ?? 'main', area: areaBySection(page?.section)?.label }),
    [page?.icon, page?.section]);
  const pagesOf = (a: Area) => all.filter((i) => i.section === a.section);
  // areas the user opened or closed with the arrow; the area you move into opens again
  const [toggled, setToggled] = useState<Record<string, boolean>>({});
  const isOpen = (a: Area) => toggled[a.code] ?? a === currentArea;
  useEffect(() => {
    if (currentArea) setToggled((t) => { const rest = { ...t }; delete rest[currentArea.code]; return rest; });
  }, [currentArea]);
  // the page you are on is always visible in the sidebar, also when the list is longer than the screen
  const sideScroll = useRef<HTMLDivElement>(null);
  useEffect(() => {
    sideScroll.current?.querySelector('[aria-current="page"]')?.scrollIntoView?.({ block: 'nearest' });
  }, [location.pathname]);

  const nav = (onClick?: () => void) => (
    <nav className="flex flex-col gap-1.5" aria-label="Main">
      <SideLink item={home} onClick={onClick} />
      {common.map((i) => <SideLink key={i.to} item={i} onClick={onClick} />)}
      <p className="mb-1 mt-4 px-3 text-[11px] font-semibold uppercase tracking-[0.08em] text-muted">Areas</p>
      {shown.map((a) => (
        <AreaGroup key={a.code} area={a} pages={pagesOf(a)} open={isOpen(a)} current={a === currentArea}
          onToggle={() => setToggled((t) => ({ ...t, [a.code]: !isOpen(a) }))} onClick={onClick} />
      ))}
      <div className="my-3 border-t border-border/70" />
      {account.map((i) => <SideLink key={i.to} item={i} onClick={onClick} />)}
    </nav>
  );

  const onHub = location.pathname.startsWith('/area/');
  const crumbs: { label: string; to?: string }[] = [];
  if (location.pathname === '/') crumbs.push({ label: 'Today' });
  else if (page?.section === 'account') crumbs.push({ label: page.label });
  else {
    if (currentArea) crumbs.push({ label: currentArea.label, to: areaPath(currentArea) });
    if (!onHub && page && page.to !== '/') crumbs.push({ label: page.label });
  }

  const mobileItems: { to: string; label: string; icon: NavItem['icon']; end?: boolean }[] = [
    { to: '/', label: 'Today', icon: LayoutDashboard, end: true },
    ...enabled.map((a) => ({ to: areaPath(a), label: a.label, icon: a.icon })),
  ];

  return (
    <div className="min-h-screen md:flex">
      <a href="#main" className="sr-only focus:not-sr-only focus:absolute focus:left-2 focus:top-2 focus:z-50 focus:rounded-lg focus:bg-surface focus:px-3 focus:py-2">
        Skip to content
      </a>

      <aside className="glass sticky top-0 hidden h-screen w-[264px] shrink-0 flex-col border-r px-4 py-6 md:flex">
        <Brand />
        <div ref={sideScroll} className="mt-8 flex-1 overflow-y-auto pl-1">{nav()}</div>
        <Link to="/settings#areas"
              className="mt-4 flex items-center gap-2 rounded-xl px-3 py-2 text-xs font-medium text-muted transition-colors hover:bg-surface-2 hover:text-fg">
          <SlidersHorizontal className="h-3.5 w-3.5" /> Choose which areas you see
        </Link>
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
          {crumbs.length > 0 && (
            <nav className="hidden items-center gap-2 text-sm md:flex" aria-label="Breadcrumb">
              <Link to="/" className="text-muted hover:text-fg">DayOra</Link>
              {crumbs.map((c, i) => (
                <span key={c.label} className="flex items-center gap-2">
                  <span className="text-muted/50" aria-hidden>/</span>
                  {c.to && i < crumbs.length - 1
                    ? <Link to={c.to} className="text-muted hover:text-fg">{c.label}</Link>
                    : <span className="font-semibold">{c.label}</span>}
                </span>
              ))}
            </nav>
          )}
          <div className="ml-auto flex items-center gap-1">
            <ThemeToggle />
            {header.map(({ id, component: Item }) => <Item key={id} />)}
          </div>
        </header>

        <main id="main" key={location.pathname} className="mx-auto w-full max-w-6xl flex-1 animate-fade-in px-4 pb-28 pt-6 md:px-8 md:pb-12">
          <PageMetaContext.Provider value={meta}><Outlet /></PageMetaContext.Provider>
        </main>

        <nav className="glass fixed inset-x-3 bottom-3 z-30 grid rounded-2xl border p-1.5 shadow-pop md:hidden"
             style={{ gridTemplateColumns: `repeat(${mobileItems.length + 1}, minmax(0, 1fr))` }} aria-label="Bottom">
          {mobileItems.map((i) => {
            const Icon = i.icon;
            const active = i.end ? location.pathname === '/' : (currentArea && areaPath(currentArea) === i.to);
            return (
              <Link key={i.to} to={i.to}
                    className={cn('flex flex-col items-center gap-0.5 rounded-xl py-1.5 text-[11px] font-semibold transition-colors',
                      active ? 'bg-brand/10 text-brand' : 'text-muted')}>
                <Icon className="h-5 w-5" aria-hidden />
                {i.label}
              </Link>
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
