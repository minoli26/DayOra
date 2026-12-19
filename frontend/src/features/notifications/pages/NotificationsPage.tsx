import { useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Bell, CheckCheck } from 'lucide-react';
import { Button, Card, EmptyState, ErrorBanner, PageHeader, Segmented, Spinner, Tabs } from '@/components/ui';
import { notificationApi } from '../api';
import { NotificationItem } from '../components/NotificationItem';
import { PreferencesForm } from '../components/PreferencesForm';

type Tab = 'inbox' | 'settings';

/** E19-02 notification centre and E19-06 preferences. */
export function NotificationsPage() {
  const [params, setParams] = useSearchParams();
  const tab: Tab = params.get('tab') === 'settings' ? 'settings' : 'inbox';
  return (
    <div className="space-y-6">
      <PageHeader title="Notifications" description="Reminders, alerts and how you want to receive them." />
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
        <Card className="overflow-hidden p-0 sm:p-0">
          <ul className="divide-y divide-border">{data.map((n) => <NotificationItem key={n.id} n={n} />)}</ul>
        </Card>
      )}
    </div>
  );
}
