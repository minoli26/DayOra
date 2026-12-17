import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { LineChart } from 'lucide-react';
import { EmptyState, ErrorBanner, PageHeader, Spinner, Tabs } from '@/components/ui';
import { progressApi } from '../api';
import { GpaView } from '../components/GpaView';
import { ModuleProgressCard } from '../components/ModuleProgressCard';
import { WhatIfView } from '../components/WhatIfView';

type Tab = 'modules' | 'gpa' | 'whatif';

/** E14: module progress, GPA and predictions. */
export function ProgressPage() {
  const { data = [], isLoading, error } = useQuery({ queryKey: ['progress', 'modules'], queryFn: progressApi.modules });
  const [tab, setTab] = useState<Tab>('modules');
  return (
    <div>
      <PageHeader title="Progress & GPA" description="See how each module is going, keep your GPA up to date and plan the grades you need." />
      <Tabs value={tab} onChange={setTab} tabs={[{ value: 'modules', label: 'Modules' }, { value: 'gpa', label: 'GPA' }, { value: 'whatif', label: 'What if' }]} />
      <ErrorBanner error={error} />
      {isLoading ? <Spinner /> : data.length === 0 ? (
        <EmptyState icon={<LineChart className="h-8 w-8" />} title="No modules yet" description="Add your modules and graded work to see progress here." />
      ) : tab === 'modules' ? (
        <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-3">{data.map((p) => <ModuleProgressCard key={p.module.id} p={p} />)}</div>
      ) : tab === 'gpa' ? <GpaView modules={data} /> : <WhatIfView modules={data} />}
    </div>
  );
}
