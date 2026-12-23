import { PageHeader } from '@/components/ui';
import { MaterialsView } from '../components/MaterialsView';

/** E12-01: lecture materials for every module. */
export function MaterialsPage() {
  return (
    <div>
      <PageHeader title="Lecture materials" description="Keep slides, notes and handouts organised by module and week. DayOra reads the text of each file, so you can make quizzes and ask questions about your notes." />
      <MaterialsView />
    </div>
  );
}
