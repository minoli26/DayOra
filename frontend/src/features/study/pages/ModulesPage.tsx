import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { BookOpen, CalendarRange, GraduationCap, Plus, Settings2 } from 'lucide-react';
import { Button, Card, EmptyState, ErrorBanner, PageHeader, ProgressBar, Spinner, StatCard } from '@/components/ui';
import { formatDate } from '@/lib/format';
import { studyApi, studyKeys } from '../api';
import { ModuleModal } from '../components/ModuleForm';
import { SemesterForm, SemesterModal } from '../components/SemesterModal';
import { textTint } from '@/lib/tint';

/** E09-01 / E09-02: the active semester and its modules. */
export function ModulesPage() {
  const active = useQuery({ queryKey: [...studyKeys.semesters, 'active'], queryFn: studyApi.activeSemester });
  const semester = active.data;
  const modules = useQuery({ queryKey: studyKeys.modules(semester?.id), queryFn: () => studyApi.modules(semester!.id), enabled: Boolean(semester) });
  const [adding, setAdding] = useState(false);
  const [managing, setManaging] = useState(false);

  if (active.isLoading) return <Spinner />;
  if (!semester) {
    return (
      <div>
        <PageHeader title="Modules" description="Set up your semester, then add the modules you are taking." />
        <ErrorBanner error={active.error} />
        <Card className="mx-auto max-w-lg">
          <h2 className="mb-4 flex items-center gap-2 text-lg font-semibold"><GraduationCap className="h-5 w-5 text-brand" /> Start your semester</h2>
          <SemesterForm onDone={() => active.refetch()} />
        </Card>
        <SemesterModal open={managing} onClose={() => setManaging(false)} />
      </div>
    );
  }

  const list = modules.data ?? [];
  const progress = semester.totalWeeks ? (semester.weekNumber / semester.totalWeeks) * 100 : 0;
  return (
    <div>
      <PageHeader title="Modules" description={`${semester.name} - ${formatDate(semester.startDate)} to ${formatDate(semester.endDate)}`}
                  actions={<>
                    <Button variant="secondary" icon={<Settings2 className="h-4 w-4" />} onClick={() => setManaging(true)}>Semesters</Button>
                    <Button icon={<Plus className="h-4 w-4" />} onClick={() => setAdding(true)}>Add module</Button>
                  </>} />
      <ErrorBanner error={modules.error} />
      <div className="mb-6 grid grid-cols-2 gap-3 sm:grid-cols-3 sm:gap-4">
        <div className="col-span-2 sm:col-span-1">
          <StatCard label="Semester week" value={semester.weekNumber ? `Week ${semester.weekNumber} of ${semester.totalWeeks}` : 'Not started'} icon={<CalendarRange className="h-5 w-5" />}
                    hint={<ProgressBar value={progress} label="Semester progress" />} />
        </div>
        <StatCard label="Modules" value={semester.moduleCount} icon={<BookOpen className="h-5 w-5" />} />
        <StatCard label="Credits" value={semester.totalCredits} icon={<GraduationCap className="h-5 w-5" />} />
      </div>
      {modules.isLoading ? <Spinner /> : list.length === 0 ? (
        <EmptyState icon={<BookOpen className="h-8 w-8" />} title="No modules yet" description="Add each module with its code, credits and lecturer."
                    action={<Button onClick={() => setAdding(true)}>Add module</Button>} />
      ) : (
        <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-3">
          {list.map((m) => (
            <Link key={m.id} to={`/study/modules/${m.id}`} className="group">
              <Card className="h-full border-l-4 transition-shadow group-hover:shadow-pop" style={{ borderLeftColor: m.color }}>
                <p className="text-xs font-semibold uppercase tracking-wide" style={textTint(m.color)}>{m.code}</p>
                <h3 className="mt-1 font-semibold leading-snug">{m.name}</h3>
                <p className="mt-2 text-sm text-muted">{m.credits} credits{m.lecturer ? ` - ${m.lecturer}` : ''}</p>
                <p className="mt-1 text-xs text-muted">{m.weeklySlots} classes a week ({m.weeklyHours} h)</p>
              </Card>
            </Link>
          ))}
        </div>
      )}
      <ModuleModal open={adding} semesterId={semester.id} onClose={() => setAdding(false)} />
      <SemesterModal open={managing} onClose={() => setManaging(false)} />
    </div>
  );
}
