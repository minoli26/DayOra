import { useState } from 'react';
import { Link, Navigate, useParams } from 'react-router-dom';
import { ArrowRight, EyeOff } from 'lucide-react';
import { Button, CardBoundary, ErrorBanner } from '@/components/ui';
import { api } from '@/lib/api';
import { cn } from '@/lib/cn';
import { useAuthStore, type SessionUser } from '@/stores/authStore';
import { dashboardWidgets, useNavItems } from '@/app/registry';
import { areaBySlug, useEnabledAreas } from '@/app/areas';

/**
 * Overview page of one area (Money, Study, Work, Personal): a card for each of its pages and the area's
 * at-a-glance widgets. Opened by clicking the area in the sidebar.
 */
export function AreaPage() {
  const { slug } = useParams();
  const area = areaBySlug(slug);
  const enabled = useEnabledAreas();
  const setUser = useAuthStore((s) => s.setUser);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<unknown>(null);
  const allPages = useNavItems();

  if (!area) return <Navigate to="/" replace />;

  const pages = allPages.filter((i) => i.section === area.section);
  const widgets = dashboardWidgets().filter((w) => w.section === area.section);
  const isOn = enabled.includes(area);
  const Icon = area.icon;

  async function switchOn() {
    if (!area) return;
    setSaving(true);
    setError(null);
    try {
      const user = await api<SessionUser>('/api/me/profile', {
        method: 'PUT',
        body: { areas: [...enabled.map((a) => a.code), area.code] },
      });
      setUser(user);
    } catch (err) {
      setError(err);
    } finally {
      setSaving(false);
    }
  }

  return (
    <div className="flex flex-col gap-6">
      <section className={cn('relative overflow-hidden rounded-3xl bg-gradient-to-br p-6 text-white shadow-glow sm:p-8', area.hero)}>
        <div className="pointer-events-none absolute -right-16 -top-20 h-64 w-64 rounded-full bg-white/10 blur-2xl" aria-hidden />
        <div className="relative flex items-center gap-4">
          <span className="flex h-14 w-14 shrink-0 items-center justify-center rounded-2xl bg-white/15 ring-1 ring-white/25">
            <Icon className="h-7 w-7" aria-hidden />
          </span>
          <div>
            <h1 className="text-3xl font-extrabold tracking-tight">{area.label}</h1>
            <p className="mt-1 text-sm text-white/90 sm:text-base">{area.tagline}</p>
          </div>
        </div>
      </section>

      {!isOn && (
        <div className="flex flex-col gap-3 rounded-2xl border border-border bg-surface p-4 sm:flex-row sm:items-center">
          <EyeOff className="h-5 w-5 shrink-0 text-muted" aria-hidden />
          <p className="flex-1 text-sm text-muted">{area.label} is switched off, so it isn't in your menu or on your Today page.</p>
          <Button onClick={switchOn} loading={saving}>Add {area.label} to my menu</Button>
        </div>
      )}
      <ErrorBanner error={error} />

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
        {pages.map((p) => {
          const PageIcon = p.icon;
          return (
            <Link key={p.to} to={p.to}
                  className="card card-hover group flex items-start gap-4 p-5">
              <span className={cn('flex h-11 w-11 shrink-0 items-center justify-center rounded-xl', area.tile)}>
                <PageIcon className="h-5 w-5" aria-hidden />
              </span>
              <span className="min-w-0 flex-1">
                <span className="flex items-center gap-1 font-semibold">
                  {p.label}
                  <ArrowRight className="h-4 w-4 opacity-0 transition-all group-hover:translate-x-0.5 group-hover:opacity-60" aria-hidden />
                </span>
                {p.description && <span className="mt-0.5 block text-sm text-muted">{p.description}</span>}
              </span>
            </Link>
          );
        })}
      </div>

      {widgets.length > 0 && (
        <section className="flex flex-col gap-3">
          <h2 className="text-lg font-bold tracking-tight">At a glance</h2>
          <div className="grid grid-cols-1 gap-5 md:grid-cols-2 lg:grid-cols-3">
            {widgets.map(({ id, component: Widget, span }) => (
              <div key={id} className={cn('min-w-0 [&>.card]:h-full', span && span > 1 && 'md:col-span-2')}>
                <CardBoundary><Widget /></CardBoundary>
              </div>
            ))}
          </div>
        </section>
      )}
    </div>
  );
}
