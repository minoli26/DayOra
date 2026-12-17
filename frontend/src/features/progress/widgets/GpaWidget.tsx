import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { Award } from 'lucide-react';
import { Card, CardHeader } from '@/components/ui';
import { fmtGpa, progressApi } from '../api';

export function GpaWidget() {
  const { data } = useQuery({ queryKey: ['progress', 'gpa'], queryFn: progressApi.gpa });
  return (
    <Card>
      <CardHeader title="GPA" icon={<Award className="h-5 w-5" />} action={<Link to="/progress" className="text-sm text-brand">Details</Link>} />
      <p className="text-3xl font-bold">{fmtGpa(data?.cumulativeGpa)}</p>
      <p className="text-xs text-muted">cumulative - {data?.totalCredits ?? 0} credits graded</p>
    </Card>
  );
}
