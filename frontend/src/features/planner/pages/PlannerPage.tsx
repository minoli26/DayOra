import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { CalendarRange, GripVertical, ListOrdered, ShieldAlert } from 'lucide-react';
import { Card, CardHeader, ErrorBanner, PageHeader, Spinner } from '@/components/ui';
import { plannerApi, plannerKey, type PlanBlock, type PlannerSettings } from '../api';
import { PlanHero } from '../components/PlanHero';
import { RiskAlerts } from '../components/RiskAlerts';
import { WeekPreview } from '../components/WeekPreview';
import { PriorityList } from '../components/PriorityList';
import { SettingsCard } from '../components/SettingsCard';
import { BlockPanel } from '../components/BlockPanel';

/** E24 auto study scheduler: priorities, a proposed week to review, accept and lock, and deadline risk. */
export function PlannerPage() {
  const qc = useQueryClient();
  const { data: view, isLoading, error } = useQuery({ queryKey: plannerKey, queryFn: plannerApi.view });
  const [selected, setSelected] = useState<PlanBlock | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const refresh = () => {
    qc.invalidateQueries({ queryKey: plannerKey });
    qc.invalidateQueries({ queryKey: ['calendar'] });
    qc.invalidateQueries({ queryKey: ['today'] });
    qc.invalidateQueries({ queryKey: ['study-sessions'] });
  };
  const generate = useMutation({ mutationFn: plannerApi.generate, onSuccess: (v) => { qc.setQueryData(plannerKey, v); setNotice(null); } });
  const replan = useMutation({ mutationFn: plannerApi.replan, onSuccess: (r) => { setNotice(r.summary); refresh(); } });
  const accept = useMutation({
    mutationFn: (ids?: string[]) => plannerApi.accept(ids),
    onSuccess: (r) => {
      setSelected(null);
      setNotice(`${r.accepted} ${r.accepted === 1 ? 'block' : 'blocks'} added to your calendar.${r.skipped ? ` ${r.skipped} skipped: ${r.problems.join('; ')}` : ''}`);
      refresh();
    },
  });
  const move = useMutation({ mutationFn: ({ id, start }: { id: string; start: string }) => plannerApi.move(id, start), onSuccess: refresh });
  const lock = useMutation({ mutationFn: ({ id, locked }: { id: string; locked: boolean }) => plannerApi.lock(id, locked), onSuccess: (b) => { setSelected(b); refresh(); } });
  const remove = useMutation({ mutationFn: (id: string) => plannerApi.remove(id), onSuccess: () => { setSelected(null); refresh(); } });
  const save = useMutation({
    mutationFn: async (s: Omit<PlannerSettings, 'lastReplanAt' | 'lastReplanReason'>) => { await plannerApi.saveSettings(s); return plannerApi.generate(); },
    onSuccess: (v) => { qc.setQueryData(plannerKey, v); setNotice('Preferences saved. Here is your new plan.'); },
  });

  const busy = generate.isPending ? 'generate' : accept.isPending ? 'accept' : replan.isPending ? 'replan' : null;
  const actionError = generate.error ?? replan.error ?? accept.error ?? move.error ?? lock.error ?? remove.error;

  return (
    <div>
      <PageHeader
        title="Study planner"
        description="DayOra fits your assignments and exams into your free time, most important first, and keeps the plan up to date."
        guide={[
          { icon: ListOrdered, title: 'Priorities', text: 'Each item gets a score from urgency, grade weight, work left and difficulty.' },
          { icon: GripVertical, title: 'Review the week', text: 'Proposed blocks are dashed. Drag them, accept them, or lock the ones you want to keep.' },
          { icon: ShieldAlert, title: 'No surprises', text: 'DayOra warns you when a deadline needs more time than you have left.' },
        ]}
      />
      <PlanHero view={view} busy={busy} error={actionError}
        onGenerate={() => generate.mutate()} onAcceptAll={() => accept.mutate(undefined)} onReplan={() => replan.mutate()} />
      {notice && <p role="status" className="mb-4 rounded-2xl border border-emerald-300/60 bg-emerald-50 px-4 py-3 text-sm font-medium text-emerald-900 dark:border-emerald-500/30 dark:bg-emerald-950/40 dark:text-emerald-100">{notice}</p>}
      {error && <ErrorBanner error={error} />}
      {isLoading && <Spinner label="Loading your plan" />}
      {view && (
        <>
          <RiskAlerts items={view.items} />
          <Card className="mb-6 overflow-hidden">
            <CardHeader title="Your week" icon={<CalendarRange className="h-5 w-5" />}
              subtitle={view.blocks.length === 0 ? 'No study blocks yet. Make a plan to see it here.' : 'Dashed = proposed · solid = in your calendar · grey = already busy. Click a block for details.'} />
            <WeekPreview view={view} onSelect={setSelected}
              onMove={(b, start, revert) => move.mutate({ id: b.id, start: start.toISOString() }, { onError: revert })} />
          </Card>
          <div className="grid gap-6 xl:grid-cols-[minmax(0,1fr)_380px]">
            <PriorityList items={view.items} />
            <SettingsCard settings={view.settings} onSave={(s) => save.mutate(s)} saving={save.isPending} error={save.error} />
          </div>
        </>
      )}
      <BlockPanel block={selected} onClose={() => setSelected(null)} pending={accept.isPending || lock.isPending || remove.isPending}
        onAccept={(b) => accept.mutate([b.id])} onLock={(b, l) => lock.mutate({ id: b.id, locked: l })} onRemove={(b) => remove.mutate(b.id)} />
    </div>
  );
}
