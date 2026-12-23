import { useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Bell, CheckCheck, ChevronDown, ChevronUp, MoonStar, Timer } from 'lucide-react';
import { Button, EmptyState, ErrorBanner, PageHeader, Segmented, Spinner, Tabs } from '@/components/ui';
import { notificationApi } from '../api';
import { NotificationItem } from '../components/NotificationItem';
import { PreferencesForm } from '../components/PreferencesForm';
import { foldBudgetAlerts, groupByAge, type InboxEntry } from '../utils';

const GUIDE = [
  { icon: Bell, title: 'Nothing gets missed', text: 'Bills, deadlines, alarms and advice arrive here. A dot marks what you have not read.' },
  { icon: Timer, title: 'Not now? Snooze', text: 'Reminders can come back in 10 minutes, an hour or tomorrow.' },
  { icon: MoonStar, title: 'You decide', text: 'In Settings you choose what to get, how to get it and your quiet hours.' },
];

type Tab = 'inbox' | 'settings';

/** E19-02 notification centre and E19-06 preferences. */
export function NotificationsPage() {
  const [params, setParams] = useSearchParams();
  const tab: Tab = params.get('tab') === 'settings' ? 'settings' : 'inbox';
  return (
    <div className="space-y-6">
      <PageHeader title="Notifications" description="Reminders, alerts and how you want to receive them." guide={GUIDE} />
      <Tabs<Tab> value={tab} onChange={(t) => setParams(t === 'inbox' ? {} : { tab: t }, { replace: true })}
        tabs={[{ value: 'inbox', label: 'Inbox' }, { value: 'settings', label: 'Settings' }]} />
      {tab === 'inbox' ? <Inbox /> : <PreferencesForm />}
    </div>
  );
}

function Inbox() {
  const qc = useQueryClient();
  const [filter, setFilter] = useState<'all' | 'unread'>('all');
  const { data = [], isLoading, error } = useQuery({
    queryKey: ['notifications', 'page', filter], queryFn: () => notificationApi.list(filter === 'unread', 100),
  });
  const readAll = useMutation({
    mutationFn: notificationApi.markAllRead, onSuccess: () => qc.invalidateQueries({ queryKey: ['notifications'] }),
  });
  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <Segmented label="Show" value={filter} onChange={setFilter}
          options={[{ value: 'all', label: 'All' }, { value: 'unread', label: 'Unread' }]} />
        <Button variant="secondary" size="sm" icon={<CheckCheck className="h-4 w-4" />} disabled={data.every((n) => n.read)}
          loading={readAll.isPending} onClick={() => readAll.mutate()}>Mark all read</Button>
      </div>
      {error && <ErrorBanner error={error} />}
      {isLoading ? <Spinner /> : data.length === 0 && !error ? (
        <EmptyState icon={<Bell className="h-6 w-6" />} title="You are all caught up"
          description="Add reminders from any item in your calendar." />
      ) : (
        groupByAge(data).map((g) => {
          const entries = foldBudgetAlerts(g.items);
          return (
            <section key={g.label} aria-label={g.label}>
              <h2 className="mb-2 mt-2 flex items-center gap-2 text-sm font-bold">{g.label}<span className="rounded-full bg-surface-2 px-2 py-0.5 text-xs font-semibold text-muted">{entries.length}</span></h2>
              <div className="card overflow-hidden">
                <ul className="divide-y divide-border/70">{entries.map((e) => <Entry key={e.n.id} e={e} />)}</ul>
              </div>
            </section>
          );
        })
      )}
    </div>
  );
}

/** The newest alert, with earlier alerts about the same budget behind a small toggle. */
function Entry({ e }: { e: InboxEntry }) {
  const [open, setOpen] = useState(false);
  if (e.older.length === 0) return <NotificationItem n={e.n} />;
  return (
    <>
      <NotificationItem n={e.n} />
      <li className="bg-surface-2/40 px-4 py-1.5">
        <button type="button" aria-expanded={open} onClick={() => setOpen(!open)}
          className="flex items-center gap-1 pl-10 text-xs font-medium text-muted hover:text-fg">
          {open ? <ChevronUp className="h-3.5 w-3.5" /> : <ChevronDown className="h-3.5 w-3.5" />}
          {open ? 'Hide' : 'Show'} {e.older.length} earlier {e.older.length === 1 ? 'alert' : 'alerts'} for this budget
        </button>
      </li>
      {open && e.older.map((n) => <NotificationItem key={n.id} n={n} />)}
    </>
  );
}
