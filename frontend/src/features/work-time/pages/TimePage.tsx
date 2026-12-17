import { useState } from 'react';
import { ChevronLeft, ChevronRight } from 'lucide-react';
import { Button, PageHeader, Tabs } from '@/components/ui';
import { formatDate, isoDate } from '@/lib/format';
import { addDays, mondayOf } from '../api';
import { EntryList, TimerCard } from '../components/TimeTracking';
import { EstimateReport } from '../components/EstimateReport';

/** E16-03 / E16-04: log work time and compare it with estimates. */
export function TimePage() {
  const [tab, setTab] = useState<'log' | 'report'>('log');
  const [monday, setMonday] = useState(() => mondayOf(new Date()));
  const from = isoDate(monday);
  const to = isoDate(addDays(monday, 6));
  return (
    <div>
      <PageHeader title="Time tracking" description="Time your work, fix entries by hand and see where your estimates were off." />
      <div className="flex flex-col gap-4">
        <TimerCard />
        <div className="flex flex-wrap items-center justify-between gap-2">
          <Tabs value={tab} onChange={setTab} tabs={[{ value: 'log', label: 'Time log' }, { value: 'report', label: 'Estimated vs actual' }]} />
          <div className="flex items-center gap-2">
            <Button variant="ghost" size="icon" aria-label="Previous week" onClick={() => setMonday(addDays(monday, -7))}><ChevronLeft className="h-4 w-4" /></Button>
            <span className="text-sm font-medium">{formatDate(monday, { day: 'numeric', month: 'short' })} - {formatDate(addDays(monday, 6), { day: 'numeric', month: 'short' })}</span>
            <Button variant="ghost" size="icon" aria-label="Next week" onClick={() => setMonday(addDays(monday, 7))}><ChevronRight className="h-4 w-4" /></Button>
          </div>
        </div>
        {tab === 'log' ? <EntryList from={from} to={to} /> : <EstimateReport from={from} to={to} />}
      </div>
    </div>
  );
}
