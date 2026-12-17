import { PageHeader } from '@/components/ui';
import { MaterialsView } from '../components/MaterialsView';

/** E12-01: lecture materials for every module. */
export function MaterialsPage() {
  return (
    <div>
      <PageHeader title="Lecture materials" description="Keep slides, notes and handouts organised by module and week. Searching and quizzes from these files arrive in Sprint 4." />
      <MaterialsView />
    </div>
  );
}
