import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { CalendarRange, CheckCircle2, GripVertical, Info, ListOrdered, ShieldAlert, X } from 'lucide-react';
import { Card, CardHeader, ErrorBanner, PageHeader, Spinner } from '@/components/ui';
import { cn } from '@/lib/cn';
import { hours, plannerApi, plannerKey, type PlanBlock, type PlanItem, type PlannerSettings, type PlanView } from '../api';
import { PlanHero } from '../components/PlanHero';
import { RiskAlerts } from '../components/RiskAlerts';
import { WeekPreview } from '../components/WeekPreview';
import { PriorityList } from '../components/PriorityList';
import { SettingsCard } from '../components/SettingsCard';
import { BlockPanel } from '../components/BlockPanel';
import { AddBlockModal } from '../components/AddBlockModal';

interface Notice { text: string; tone: 'done' | 'info' }

const proposedKey = (v?: PlanView) => (v?.blocks ?? []).filter((b) => b.status === 'PROPOSED').map((b) => `${b.itemId}@${b.start}`).sort().join('|');

/** What a new plan changed, in one sentence; a plan that came out the same says so instead of seeming to do nothing. */
function generated(before: PlanView | undefined, after: PlanView): Notice {
  const n = after.blocks.filter((b) => b.status === 'PROPOSED').length;
  if (n === 0) return { tone: 'info', text: 'Nothing new to plan: your calendar already has the study time that fits before your deadlines.' };
  if (proposedKey(before) === proposedKey(after)) return { tone: 'info', text: `Your plan is already the best fit. The same ${n} ${n === 1 ? 'block is' : 'blocks are'} waiting for you to accept.` };
  return { tone: 'done', text: `New plan ready: ${n} ${n === 1 ? 'block' : 'blocks'} (${hours(after.proposedMinutes)}) to review. Accept them to add them to your calendar.` };
}

/** E24 auto study scheduler: priorities, a proposed week to review, accept and lock, and deadline risk. */
export function PlannerPage() {
  const qc = useQueryClient();
  const { data: view, isLoading, error } = useQuery({ queryKey: plannerKey, queryFn: plannerApi.view });
  const [selected, setSelected] = useState<PlanBlock | null>(null);
  const [picked, setPicked] = useState<{ start: Date; end: Date } | null>(null);
  const [notice, setNotice] = useState<Notice | null>(null);

  const refresh = () => {
    qc.invalidateQueries({ queryKey: plannerKey });
    qc.invalidateQueries({ queryKey: ['calendar'] });
    qc.invalidateQueries({ queryKey: ['today'] });
    qc.invalidateQueries({ queryKey: ['study-sessions'] });
  };
  const generate = useMutation({
    mutationFn: plannerApi.generate,
    onSuccess: (v) => { setNotice(generated(view, v)); qc.setQueryData(plannerKey, v); },
  });
  const replan = useMutation({
    mutationFn: plannerApi.replan,
    onSuccess: (r) => {
      const changed = r.missed + r.moved + r.added > 0;
      setNotice(changed ? { tone: 'done', text: r.summary } : { tone: 'info', text: 'Nothing needed to change: your plan still fits your calendar.' });
      refresh();
    },
  });
  const accept = useMutation({
    mutationFn: (ids?: string[]) => plannerApi.accept(ids),
    onSuccess: (r) => {
      setSelected(null);
      setNotice({ tone: 'done', text: `${r.accepted} ${r.accepted === 1 ? 'block' : 'blocks'} added to your calendar.${r.skipped ? ` ${r.skipped} skipped: ${r.problems.join('; ')}` : ''}` });
      refresh();
    },
  });
  const add = useMutation({
    mutationFn: async ({ item, minutes, toCalendar }: { item: PlanItem; minutes: number; toCalendar: boolean }) => {
      const block = await plannerApi.add({ kind: item.kind, itemId: item.id, start: picked!.start.toISOString(), minutes });
      if (toCalendar) await plannerApi.accept([block.id]);
      return { toCalendar, title: item.title };
    },
    onSuccess: ({ toCalendar, title }) => {
      setPicked(null);
      setNotice({ tone: 'done', text: toCalendar ? `Study block for ${title} added to your calendar.` : `Study block for ${title} added to your plan. Accept it when you are ready.` });
      refresh();
    },
  });
  const move = useMutation({ mutationFn: ({ id, start }: { id: string; start: string }) => plannerApi.move(id, start), onSuccess: refresh });
  const lock = useMutation({ mutationFn: ({ id, locked }: { id: string; locked: boolean }) => plannerApi.lock(id, locked), onSuccess: (b) => { setSelected(b); refresh(); } });
  const remove = useMutation({ mutationFn: (id: string) => plannerApi.remove(id), onSuccess: () => { setSelected(null); refresh(); } });
  const save = useMutation({
    mutationFn: async (s: Omit<PlannerSettings, 'lastReplanAt' | 'lastReplanReason'>) => { await plannerApi.saveSettings(s); return plannerApi.generate(); },
    onSuccess: (v) => { qc.setQueryData(plannerKey, v); setNotice({ tone: 'done', text: 'Preferences saved. Here is your new plan.' }); },
  });

  const busy = generate.isPending ? 'generate' : accept.isPending ? 'accept' : replan.isPending ? 'replan' : null;
  const actionError = generate.error ?? replan.error ?? accept.error ?? move.error ?? lock.error ?? remove.error;

  return (
    <div>
      <PageHeader
        title="Study planner"
        description="DayOra fits your assignments and exams into your free time, most important first, and keeps the plan up to date."
        guide={[
          { icon: ListOrdered, title: '1. Make a plan', text: 'Each assignment and exam gets a priority from urgency, grade weight, work left and difficulty.' },
          { icon: GripVertical, title: '2. Review the week', text: 'Proposed blocks are dashed. Drag them, click an empty time to add one, or accept them.' },
          { icon: ShieldAlert, title: '3. No surprises', text: 'DayOra warns you when a deadline needs more time than you have left.' },
        ]}
      />
      <PlanHero view={view} busy={busy} error={actionError}
        onGenerate={() => generate.mutate()} onAcceptAll={() => accept.mutate(undefined)} onReplan={() => replan.mutate()} />
      {notice && (
        <div role="status" className={cn('mb-6 flex animate-fade-in items-start gap-3 rounded-2xl border px-4 py-3 text-sm font-medium shadow-sm',
          notice.tone === 'done'
            ? 'border-emerald-300/60 bg-emerald-50 text-emerald-900 dark:border-emerald-500/30 dark:bg-emerald-950/40 dark:text-emerald-100'
            : 'border-sky-300/60 bg-sky-50 text-sky-900 dark:border-sky-500/30 dark:bg-sky-950/40 dark:text-sky-100')}>
          {notice.tone === 'done' ? <CheckCircle2 className="mt-0.5 h-5 w-5 shrink-0" aria-hidden /> : <Info className="mt-0.5 h-5 w-5 shrink-0" aria-hidden />}
          <p className="flex-1">{notice.text}</p>
          <button type="button" onClick={() => setNotice(null)} aria-label="Close message" className="rounded-lg p-1 opacity-70 hover:opacity-100"><X className="h-4 w-4" aria-hidden /></button>
        </div>
      )}
      {error && <ErrorBanner error={error} />}
      {isLoading && <Spinner label="Loading your plan" />}
      {view && (
        <>
          <RiskAlerts items={view.items} />
          <Card className="mb-6 overflow-hidden">
            <CardHeader title="Your week" icon={<CalendarRange className="h-5 w-5" />}
              subtitle={view.blocks.length === 0 ? 'No study blocks yet. Make a plan, or click an empty time to add one.' : 'Click a block for details, drag it to move it, or click an empty time to add one.'} />
            {move.error != null && <div className="mb-3"><ErrorBanner error={move.error} /></div>}
            <WeekPreview view={view} onSelect={setSelected} onPick={(start, end) => { add.reset(); setPicked({ start, end }); }}
              onMove={(b, start, revert) => move.mutate({ id: b.id, start: start.toISOString() }, { onError: revert })} />
          </Card>
          <div className="grid gap-6 xl:grid-cols-[minmax(0,1fr)_380px]">
            <PriorityList items={view.items} />
            <SettingsCard settings={view.settings} onSave={(s) => save.mutate(s)} saving={save.isPending} error={save.error} />
          </div>
          {picked && (
            <AddBlockModal start={picked.start} end={picked.end} items={view.items} defaultMinutes={view.settings.blockMinutes}
              onClose={() => setPicked(null)} pending={add.isPending} error={add.error}
              onAdd={(item, minutes, toCalendar) => add.mutate({ item, minutes, toCalendar })} />
          )}
        </>
      )}
      <BlockPanel block={selected} onClose={() => setSelected(null)} pending={accept.isPending || lock.isPending || remove.isPending}
        onAccept={(b) => accept.mutate([b.id])} onLock={(b, l) => lock.mutate({ id: b.id, locked: l })} onRemove={(b) => remove.mutate(b.id)} />
    </div>
  );
}
