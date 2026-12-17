import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { Gauge } from 'lucide-react';
import { Card, CardHeader, ProgressBar } from '@/components/ui';
import { hoursText, workTimeApi } from '../api';

/** This week's total workload against the weekly limit (E16-05). */
export function WorkloadWidget() {
  const { data } = useQuery({ queryKey: ['work-time', 'workload', 'current'], queryFn: () => workTimeApi.workload() });
  return (
    <Card>
      <CardHeader title="Workload" icon={<Gauge className="h-5 w-5" />} action={<Link to="/workload" className="text-sm text-brand">Details</Link>} />
      {data ? (
        <>
          <p className="text-2xl font-bold">{hoursText(data.totalMinutes)} <span className="text-sm font-normal text-muted">of {data.limitHours} h</span></p>
          <ProgressBar value={Math.min(100, data.percent)} tone={data.overloaded ? 'danger' : data.percent >= 85 ? 'warning' : 'brand'} label="Weekly workload" />
          <p className="mt-1 text-xs text-muted">{data.overloaded ? 'Over your limit this week' : 'Classes, study, work and personal time this week'}</p>
        </>
      ) : <p className="text-sm text-muted">Loading...</p>}
    </Card>
  );
}
