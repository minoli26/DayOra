import { Link } from 'react-router-dom';
import { ArrowRight, CalendarDays, LayoutDashboard } from 'lucide-react';
import { dashboardWidgets } from '@/app/registry';
import { areaPath, useEnabledAreas } from '@/app/areas';
import { EmptyState } from '@/components/ui';
import { useAuthStore } from '@/stores/authStore';
import { cn } from '@/lib/cn';

function greeting(hour: number) {
  if (hour < 12) return 'Good morning';
  if (hour < 17) return 'Good afternoon';
  return 'Good evening';
}

/** Today dashboard shell. Each feature adds its own widget (money summary, budgets, bills, goals...). */
export function DashboardPage() {
  const user = useAuthStore((s) => s.user);
  const areas = useEnabledAreas();
  // Only the areas the user switched on; widgets without an area (e.g. general ones) always show.
  const widgets = dashboardWidgets().filter((w) => !w.areaOnly && (w.section === 'main' || areas.some((a) => a.section === w.section)));
  const today = new Date();
  const span = { 1: '', 2: 'lg:col-span-2', 3: 'lg:col-span-3' } as const;

  return (
    <div className="flex flex-col gap-6">
      <section className="relative overflow-hidden rounded-3xl bg-gradient-to-br from-teal-600 via-teal-700 to-indigo-700 p-6 text-white shadow-glow sm:p-8">
        <div className="pointer-events-none absolute -right-16 -top-20 h-64 w-64 rounded-full bg-white/10 blur-2xl" aria-hidden />
        <div className="pointer-events-none absolute -bottom-24 right-24 h-56 w-56 rounded-full bg-white/10 blur-2xl" aria-hidden />
        <div className="relative">
          <p className="flex items-center gap-2 text-sm font-medium text-white/80">
            <CalendarDays className="h-4 w-4" />
            {today.toLocaleDateString('en-GB', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' })}
          </p>
          <h1 className="mt-2 text-3xl font-extrabold tracking-tight sm:text-4xl">
            {greeting(today.getHours())}{user?.name ? `, ${user.name.split(' ')[0]}` : ''}
          </h1>
          <p className="mt-2 max-w-xl text-sm text-white/85 sm:text-base">
            Manage your money. Organise your time. Balance your life.
          </p>
          {areas.length > 0 && (
            <div className="mt-5 flex flex-wrap gap-2">
              {areas.map((s) => {
                const Icon = s.icon;
                return (
                  <Link key={s.code} to={areaPath(s)}
                        className="inline-flex items-center gap-1.5 rounded-full bg-white/15 px-3.5 py-1.5 text-sm font-semibold text-white ring-1 ring-white/25 backdrop-blur transition hover:bg-white/25">
                    <Icon className="h-4 w-4" /> {s.label} <ArrowRight className="h-3.5 w-3.5 opacity-70" />
                  </Link>
                );
              })}
            </div>
          )}
        </div>
      </section>

      {widgets.length === 0 ? (
        <EmptyState icon={<LayoutDashboard className="h-8 w-8" />} title="Your day at a glance"
                    description="Widgets appear here as features are added." />
      ) : (
        <div className="grid grid-cols-1 gap-5 md:grid-cols-2 lg:grid-cols-3">
          {widgets.map(({ id, component: Widget, span: s = 1 }, i) => (
            <div key={id}
                 className={cn('min-w-0 animate-fade-in empty:hidden transition-transform duration-200 hover:-translate-y-0.5 [&>.card]:h-full', span[s], s > 1 && 'md:col-span-2')}
                 style={{ animationDelay: `${i * 60}ms` }}>
              <Widget />
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
