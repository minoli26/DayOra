import type { ReactNode } from 'react';
import { Link } from 'react-router-dom';
import { AlarmClock, ArrowRight, CalendarCheck2, CalendarDays, Flag, Gauge, LayoutDashboard, Sun, type LucideIcon } from 'lucide-react';
import { dashboardWidgets, type ResolvedWidget } from '@/app/registry';
import { AREAS, areaBySection, areaPath, useEnabledAreas, type Area } from '@/app/areas';
import { CardBoundary, EmptyState } from '@/components/ui';
import { useToday, useNow } from '@/features/today/hooks';
import { dayFacts } from '@/features/today/utils';
import { useAuthStore } from '@/stores/authStore';
import { cn } from '@/lib/cn';

function greeting(hour: number) {
  if (hour < 5) return 'Good night';
  if (hour < 12) return 'Good morning';
  if (hour < 17) return 'Good afternoon';
  return 'Good evening';
}

/** Card accent per area, so a widget shows at a glance which part of life it is about. */
const ACCENT: Record<string, string> = {
  finance: '[&>.card]:border-t-4 [&>.card]:border-t-teal-500',
  study: '[&>.card]:border-t-4 [&>.card]:border-t-indigo-500',
  work: '[&>.card]:border-t-4 [&>.card]:border-t-amber-500',
  personal: '[&>.card]:border-t-4 [&>.card]:border-t-rose-500',
};

interface Group {
  key: string;
  title: string;
  area?: Area;
  widgets: ResolvedWidget[];
}

/**
 * The Today page: a greeting that already says how the day looks, then "Your day" (advice, timeline, priorities,
 * what is coming), then one block per area in that area's colour. Each feature still brings its own widget.
 */
export function DashboardPage() {
  const areas = useEnabledAreas();
  // Only the areas the user switched on; widgets without an area (e.g. general ones) always show.
  const widgets = dashboardWidgets().filter((w) => !w.areaOnly && (w.section === 'main' || areas.some((a) => a.section === w.section)));
  const groups = groupWidgets(widgets);

  return (
    <div className="flex flex-col gap-8">
      <Hero areas={areas} />
      {widgets.length === 0 ? (
        <EmptyState icon={<LayoutDashboard className="h-8 w-8" />} title="Your day at a glance"
                    description="Widgets appear here as features are added." />
      ) : groups.map((g) => <WidgetGroup key={g.key} group={g} />)}
    </div>
  );
}

/** "Your day" first, then the areas in sidebar order. Workload counts every area, so it sits with work and personal. */
function groupWidgets(widgets: ResolvedWidget[]): Group[] {
  const day = widgets.filter((w) => w.section === 'main' && w.id !== 'workload');
  const groups: Group[] = [{ key: 'day', title: 'Your day', widgets: day }];
  for (const a of AREAS) {
    const list = widgets.filter((w) => w.section === a.section);
    if (list.length) groups.push({ key: a.section, title: a.label, area: a, widgets: list });
  }
  const workload = widgets.find((w) => w.id === 'workload');
  if (workload) {
    // small areas (one or two cards) share a row with the weekly workload instead of standing alone
    const small = groups.filter((g) => g.area && g.widgets.length < 2 && (g.key === 'work' || g.key === 'personal'));
    const rest = groups.filter((g) => !small.includes(g));
    rest.push({ key: 'week', title: 'Your week', widgets: [workload, ...small.flatMap((g) => g.widgets)] });
    return rest.filter((g) => g.widgets.length > 0);
  }
  return groups.filter((g) => g.widgets.length > 0);
}

function WidgetGroup({ group }: { group: Group }) {
  const Icon = group.area?.icon ?? (group.key === 'week' ? Gauge : Sun);
  const cols = Math.min(3, group.widgets.reduce((n, w) => n + (w.span ?? 1), 0));
  return (
    <section aria-label={group.title} className="flex flex-col gap-3">
      <div className="flex items-center gap-2.5">
        <span className={cn('flex h-8 w-8 items-center justify-center rounded-xl', group.area?.tile ?? 'bg-brand/15 text-brand')}>
          <Icon className="h-4 w-4" aria-hidden />
        </span>
        <h2 className="text-lg font-bold tracking-tight">{group.title}</h2>
        {group.area && (
          <Link to={areaPath(group.area)} className="ml-auto inline-flex items-center gap-1 text-sm font-medium text-muted hover:text-fg">
            Open {group.area.label} <ArrowRight className="h-3.5 w-3.5" />
          </Link>
        )}
      </div>
      <div className={cn('grid grid-cols-1 gap-5 md:grid-cols-2 lg:grid-flow-row-dense', cols >= 3 ? 'lg:grid-cols-3' : cols === 2 ? 'lg:grid-cols-2' : 'lg:grid-cols-1')}>
        {group.widgets.map(({ id, component: Widget, span: s = 1, section }, i) => (
          <div key={id}
               className={cn('min-w-0 animate-fade-in empty:hidden transition-transform duration-200 hover:-translate-y-0.5 [&>.card]:h-full',
                 s === 3 && 'md:col-span-2 lg:col-span-3',
                 // a wide card sits next to a column of small ones instead of leaving a gap
                 s === 2 && 'md:col-span-2 lg:row-span-2',
                 ACCENT[areaBySection(section)?.section ?? ''])}
               style={{ animationDelay: `${i * 60}ms` }}>
            <CardBoundary><Widget /></CardBoundary>
          </div>
        ))}
      </div>
    </section>
  );
}

/** The greeting, with four facts about today instead of a slogan. */
function Hero({ areas }: { areas: Area[] }) {
  const user = useAuthStore((s) => s.user);
  const { data } = useToday();
  const now = useNow();
  const today = new Date(now);
  const facts = data ? dayFacts(data, now) : null;

  return (
    <section className="relative overflow-hidden rounded-3xl bg-gradient-to-br from-teal-700 via-teal-700 to-indigo-700 p-6 text-white shadow-glow sm:p-8">
      <div className="pointer-events-none absolute -right-16 -top-20 h-64 w-64 rounded-full bg-white/10 blur-2xl" aria-hidden />
      <div className="pointer-events-none absolute -bottom-24 right-24 h-56 w-56 rounded-full bg-white/10 blur-2xl" aria-hidden />
      <div className="relative">
        <p className="flex items-center gap-2 text-sm font-medium text-white/90">
          <CalendarDays className="h-4 w-4" />
          {today.toLocaleDateString('en-GB', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' })}
        </p>
        <h1 className="mt-2 text-3xl font-extrabold tracking-tight sm:text-4xl">
          {greeting(today.getHours())}{user?.name ? `, ${user.name.split(' ')[0]}` : ''}
        </h1>
        <p className="mt-2 max-w-2xl text-sm text-white/90 sm:text-base">
          {facts ? facts.sentence : 'Manage your money. Organise your time. Balance your life.'}
        </p>

        {facts && (
          <div className="mt-5 grid grid-cols-2 gap-2.5 lg:grid-cols-4" aria-label="Today in short">
            <Fact icon={AlarmClock} label="Next up" value={facts.next ?? 'Nothing else today'} hint={facts.nextWhen} to="/calendar" />
            <Fact icon={CalendarCheck2} label="Today" value={`${facts.done} of ${facts.total} done`} hint={facts.total ? 'on your timeline' : 'a free day'} to="/calendar" />
            <Fact icon={Flag} label="Do first" value={facts.top ?? 'Nothing urgent'} hint={facts.topWhy} to="/tasks" />
            <Fact icon={CalendarDays} label="Next 7 days" value={`${facts.dueSoon} due`} hint={facts.overdue ? `${facts.overdue} overdue` : 'nothing overdue'} warn={facts.overdue > 0} />
          </div>
        )}

        {areas.length > 0 && (
          <div className="mt-5 flex flex-wrap gap-2">
            {areas.map((s) => {
              const Icon = s.icon;
              return (
                <Link key={s.code} to={areaPath(s)}
                      className="inline-flex items-center gap-1.5 rounded-full bg-black/15 px-3.5 py-1.5 text-sm font-semibold text-white ring-1 ring-white/25 backdrop-blur transition hover:bg-black/25">
                  <Icon className="h-4 w-4" /> {s.label} <ArrowRight className="h-3.5 w-3.5 opacity-70" />
                </Link>
              );
            })}
          </div>
        )}
      </div>
    </section>
  );
}

function Fact({ icon: Icon, label, value, hint, to, warn }: { icon: LucideIcon; label: string; value: string; hint?: ReactNode; to?: string; warn?: boolean }) {
  const body = (
    <>
      <p className="flex items-center gap-1.5 text-[11px] font-semibold uppercase tracking-wide text-white/90"><Icon className="h-3.5 w-3.5" aria-hidden />{label}</p>
      <p className="mt-1 line-clamp-2 text-sm font-bold leading-snug sm:text-base">{value}</p>
      {hint && <p className={cn('mt-0.5 truncate text-xs', warn ? 'font-semibold text-amber-200' : 'text-white/90')}>{hint}</p>}
    </>
  );
  const cls = 'block min-w-0 rounded-2xl bg-black/15 p-3 ring-1 ring-white/20 backdrop-blur transition';
  return to ? <Link to={to} className={cn(cls, 'hover:bg-black/25')}>{body}</Link> : <div className={cls}>{body}</div>;
}
