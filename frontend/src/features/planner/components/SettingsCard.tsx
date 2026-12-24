import { useEffect, useState } from 'react';
import { Settings2 } from 'lucide-react';
import { Button, Card, CardHeader, ErrorBanner, Select, Toggle } from '@/components/ui';
import { WINDOW_LABEL, type PlannerSettings, type StudyWindow } from '../api';

const WINDOWS: StudyWindow[] = ['MORNING', 'AFTERNOON', 'EVENING', 'NIGHT'];
type Editable = Omit<PlannerSettings, 'lastReplanAt' | 'lastReplanReason'>;

/** E24-03 preferences: when to study, how much a day, block and break length, how far ahead. */
export function SettingsCard({ settings, onSave, saving, error }: {
  settings: PlannerSettings;
  onSave: (s: Editable) => void;
  saving: boolean;
  error?: unknown;
}) {
  const [form, setForm] = useState<Editable>(settings);
  useEffect(() => setForm(settings), [settings]);
  const set = <K extends keyof Editable>(k: K, v: Editable[K]) => setForm((f) => ({ ...f, [k]: v }));
  const toggleWindow = (w: StudyWindow) =>
    set('windows', form.windows.includes(w) ? form.windows.filter((x) => x !== w) : [...form.windows, w]);

  return (
    <Card>
      <CardHeader title="My preferences" subtitle="The plan follows these. Lectures, shifts and sleep are always kept free." icon={<Settings2 className="h-5 w-5" />} />
      <form className="space-y-4" onSubmit={(e) => { e.preventDefault(); onSave(form); }}>
        <fieldset>
          <legend className="mb-2 text-sm font-medium">Best time to study</legend>
          <div className="flex flex-wrap gap-2">
            {WINDOWS.map((w) => {
              const on = form.windows.includes(w);
              return (
                <button key={w} type="button" aria-pressed={on} onClick={() => toggleWindow(w)}
                  className={`rounded-full border px-3 py-1.5 text-xs font-semibold transition ${on ? 'border-emerald-700 bg-emerald-700 text-white shadow-sm' : 'border-border bg-surface text-muted hover:border-emerald-400'}`}>
                  {WINDOW_LABEL[w]}
                </button>
              );
            })}
          </div>
          {form.windows.length === 0 && <p className="mt-1 text-xs text-rose-600">Choose at least one time of day.</p>}
        </fieldset>
        <div className="grid gap-3 sm:grid-cols-2">
          <Select label="Most study a day" value={form.maxMinutesPerDay} onChange={(e) => set('maxMinutesPerDay', Number(e.target.value))}>
            {[60, 90, 120, 180, 240, 300, 360, 480].map((m) => <option key={m} value={m}>{m / 60} hours</option>)}
          </Select>
          <Select label="Block length" value={form.blockMinutes} onChange={(e) => set('blockMinutes', Number(e.target.value))}>
            {[30, 45, 60, 90, 120].map((m) => <option key={m} value={m}>{m} minutes</option>)}
          </Select>
          <Select label="Break around blocks" value={form.breakMinutes} onChange={(e) => set('breakMinutes', Number(e.target.value))}>
            {[0, 5, 10, 15, 20, 30].map((m) => <option key={m} value={m}>{m} minutes</option>)}
          </Select>
          <Select label="Plan ahead" value={form.horizonDays} onChange={(e) => set('horizonDays', Number(e.target.value))}>
            {[3, 5, 7, 10, 14].map((d) => <option key={d} value={d}>{d} days</option>)}
          </Select>
        </div>
        <Toggle checked={form.includeWeekends} onChange={(v) => set('includeWeekends', v)} label="Study on weekends" />
        <Toggle checked={form.autoReplan} onChange={(v) => set('autoReplan', v)} label="Re-plan automatically"
          description="When a deadline, exam or your timetable changes, or a block is missed." />
        {error != null && <ErrorBanner error={error} />}
        <Button type="submit" loading={saving} disabled={form.windows.length === 0} className="w-full">Save and re-plan</Button>
      </form>
    </Card>
  );
}
