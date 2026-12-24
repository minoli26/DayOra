import { useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { ArrowLeft, Clock, ExternalLink, MapPin, Pencil, Plus } from 'lucide-react';
import { slotItems } from '@/app/registry';
import { Badge, Button, Card, CardHeader, EmptyState, ErrorBanner, Spinner, Tabs } from '@/components/ui';
import { DAYS, hhmm, SLOT_TYPE_LABEL, studyApi, studyKeys, type Slot } from '../api';
import { ModuleModal } from '../components/ModuleForm';
import { SlotModal } from '../components/SlotModal';
import { solidTint } from '@/lib/tint';

const TONE = { neutral: 'neutral', success: 'success', warning: 'warning', danger: 'danger' } as const;

/**
 * E09-04: everything about one module. Other study features add their own tabs (assignments, study logs,
 * materials, flashcards...) through the 'study.module.tabs' slot.
 */
export function ModuleDetailPage() {
  const { id = '' } = useParams();
  const { data, isLoading, error } = useQuery({ queryKey: studyKeys.module(id), queryFn: () => studyApi.module(id) });
  const extraTabs = slotItems('study.module.tabs');
  const [tab, setTab] = useState('overview');
  const [editing, setEditing] = useState(false);
  const [slot, setSlot] = useState<Slot | 'new' | null>(null);

  if (isLoading) return <Spinner />;
  if (!data) return <ErrorBanner error={error} />;
  const { module: m, semester, slots, summary } = data;
  const Active = extraTabs.find((t) => t.id === tab)?.component;

  return (
    <div>
      <Link to="/study" className="mb-3 inline-flex items-center gap-1 text-sm text-muted hover:text-fg"><ArrowLeft className="h-4 w-4" /> Modules</Link>
      <div className="mb-6 overflow-hidden rounded-3xl p-6 text-white shadow-pop" style={{ background: `linear-gradient(135deg, ${solidTint(m.color)}, #1e1b4b)` }}>
        <p className="text-sm font-semibold uppercase tracking-wider">{m.code} - {semester.name}</p>
        <h1 className="mt-1 text-2xl font-bold sm:text-3xl">{m.name}</h1>
        <p className="mt-2 text-sm opacity-90">{m.credits} credits{m.lecturer ? ` - ${m.lecturer}` : ''} - {m.weeklyHours} h of class a week</p>
        <Button variant="secondary" size="sm" className="mt-4" icon={<Pencil className="h-3.5 w-3.5" />} onClick={() => setEditing(true)}>Edit module</Button>
      </div>

      {summary.length > 0 && (
        <div className="mb-6 grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
          {summary.map((s) => (
            <Card key={s.key} className="p-4">
              <p className="text-xs text-muted">{s.label}</p>
              <p className="mt-1 font-semibold"><Badge tone={TONE[s.tone] ?? 'neutral'}>{s.value}</Badge></p>
            </Card>
          ))}
        </div>
      )}

      <Tabs value={tab} onChange={setTab} tabs={[{ value: 'overview', label: 'Timetable' }, ...extraTabs.map((t) => ({ value: t.id, label: t.label }))]} />

      {Active ? <Active moduleId={m.id} /> : (
        <Card>
          <CardHeader title="Weekly classes" subtitle="Repeat every week of the semester" icon={<Clock className="h-5 w-5" />}
                      action={<Button size="sm" icon={<Plus className="h-3.5 w-3.5" />} onClick={() => setSlot('new')}>Add class</Button>} />
          {slots.length === 0 ? <EmptyState title="No classes yet" description="Add the lecture, lab and tutorial times for this module." /> : (
            <ul className="divide-y divide-border">
              {slots.map((s) => (
                <li key={s.id} className="flex flex-wrap items-center gap-3 py-3 text-sm">
                  <span className="w-24 font-semibold">{DAYS[s.dayOfWeek - 1]}</span>
                  <span>{hhmm(s.startTime)} - {hhmm(s.endTime)}</span>
                  <Badge tone="brand">{SLOT_TYPE_LABEL[s.type]}</Badge>
                  {s.venue && <span className="flex items-center gap-1 text-muted"><MapPin className="h-3.5 w-3.5" />{s.venue}</span>}
                  {s.link && <a href={s.link} target="_blank" rel="noreferrer" className="flex items-center gap-1 text-brand"><ExternalLink className="h-3.5 w-3.5" />Join</a>}
                  <Button size="sm" variant="ghost" className="ml-auto" onClick={() => setSlot(s)}>Edit</Button>
                </li>
              ))}
            </ul>
          )}
        </Card>
      )}

      <ModuleModal open={editing} semesterId={semester.id} module={m} onClose={() => setEditing(false)} />
      <SlotModal open={slot !== null} modules={[m]} moduleId={m.id} slot={slot === 'new' || slot === null ? undefined : slot} onClose={() => setSlot(null)} />
    </div>
  );
}
