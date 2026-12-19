import { useMutation } from '@tanstack/react-query';
import { CloudOff, CloudUpload, Download, MonitorDown, RefreshCw, Smartphone, TabletSmartphone, Wifi, X } from 'lucide-react';
import { Badge, Button, Card, CardHeader, ErrorBanner, PageHeader } from '@/components/ui';
import { cn } from '@/lib/cn';
import { formatDate, formatTime } from '@/lib/format';
import type { QueuedChange } from '../db';
import { installApp, usePwaStore } from '../pwa';
import { useOfflineStore } from '../store';
import { changeText, discard, retry, syncNow } from '../sync';

const GUIDE = [
  { icon: Smartphone, title: 'Use it like an app', text: 'Install DayOra once and open it from your home screen or desktop.' },
  { icon: CloudOff, title: 'No internet, no problem', text: 'Add expenses and look at your pages even without a connection.' },
  { icon: CloudUpload, title: 'Sent by itself', text: 'What you added offline is saved to the server when you are back online.' },
];
const INSTALL = [
  { icon: Smartphone, device: 'iPhone or iPad', how: 'In Safari, tap Share, then "Add to Home Screen".' },
  { icon: TabletSmartphone, device: 'Android', how: 'Open the browser menu and choose "Install app" or "Add to Home screen".' },
  { icon: MonitorDown, device: 'Computer', how: 'Use the install icon in the address bar of Chrome or Edge.' },
];

function PendingRow({ change }: { change: QueuedChange }) {
  const again = useMutation({ mutationFn: () => retry(change) });
  const remove = useMutation({ mutationFn: () => discard(change) });
  return (
    <li className="flex flex-wrap items-center gap-3 py-3">
      <div className="min-w-0 flex-1">
        <p className="break-words text-sm font-medium">{changeText(change)}</p>
        <p className="text-xs text-muted">{formatDate(change.changedAt)}, {formatTime(change.changedAt)}</p>
        {change.error && <p className="text-xs text-danger">Not saved: {change.error}</p>}
      </div>
      {change.error ? <Button size="sm" variant="secondary" loading={again.isPending} onClick={() => again.mutate()}>Try again</Button> : <Badge>Pending sync</Badge>}
      <Button size="sm" variant="ghost" loading={remove.isPending} onClick={() => remove.mutate()} aria-label={`Remove "${changeText(change)}"`}>Remove</Button>
      <ErrorBanner error={again.error ?? remove.error} />
    </li>
  );
}

/** Installing the app, unsent entries and the results of conflicts (E28-02 .. E28-04). */
export function OfflinePage() {
  const { online, syncing, pending, notices, dismiss } = useOfflineStore();
  const { install, installed, update } = usePwaStore();
  return (
    <div className="flex flex-col gap-5">
      <PageHeader title="App and offline" description="Install DayOra and add expenses without a connection." guide={GUIDE} />

      <section aria-label="Connection" className={cn('flex items-center gap-4 rounded-2xl border p-4 sm:p-5', online ? 'border-success/30 bg-success/5' : 'border-warning/30 bg-warning/5')}>
        <span className={cn('flex h-12 w-12 shrink-0 items-center justify-center rounded-2xl', online ? 'bg-success/15 text-success' : 'bg-warning/15 text-warning')}>
          {online ? <Wifi className="h-6 w-6" aria-hidden /> : <CloudOff className="h-6 w-6" aria-hidden />}
        </span>
        <div>
          <p className="text-lg font-bold">{online ? 'You are online' : 'You are offline'}</p>
          <p className="text-sm text-muted">{pending.length > 0 ? `${pending.length} change${pending.length === 1 ? ' is' : 's are'} waiting to be sent.`
            : online ? 'Everything is up to date.' : 'You can keep adding expenses, they are safe on this device.'}</p>
        </div>
      </section>

      {notices.map((n) => (
        <div key={n.id} role="alert" className="flex items-start gap-3 rounded-2xl border border-warning/40 bg-warning/5 p-4 text-sm">
          <p className="flex-1">{n.text}</p>
          <button type="button" aria-label="Dismiss" onClick={() => dismiss(n.id)} className="rounded-lg p-1 text-muted hover:text-fg"><X className="h-4 w-4" /></button>
        </div>
      ))}

      <Card>
        <CardHeader title="Waiting to sync" icon={<RefreshCw className="h-5 w-5" />}
                    subtitle={online ? 'Sent automatically as soon as the server can be reached' : 'You are offline. Entries are safe on this device.'}
                    action={<Button size="sm" variant="secondary" loading={syncing} disabled={!online || pending.length === 0} onClick={() => void syncNow()}>Sync now</Button>} />
        {pending.length === 0
          ? <p className="text-sm text-muted">Everything is saved on the server.</p>
          : <ul className="divide-y divide-border">{pending.map((c) => <PendingRow key={c.clientId} change={c} />)}</ul>}
      </Card>

      <Card>
        <CardHeader title="Install DayOra" icon={<Smartphone className="h-5 w-5" />} subtitle="Opens from your home screen like any other app" />
        {installed ? <p className="text-sm">DayOra is installed on this device.</p>
          : install ? <Button icon={<Download className="h-4 w-4" />} onClick={() => void installApp()}>Install</Button>
          : (
            <ul className="grid gap-3 sm:grid-cols-3">
              {INSTALL.map(({ icon: Icon, device, how }) => (
                <li key={device} className="rounded-2xl bg-surface-2 p-4">
                  <Icon className="h-6 w-6 text-brand" aria-hidden />
                  <p className="mt-2 text-sm font-semibold">{device}</p>
                  <p className="mt-1 text-sm text-muted">{how}</p>
                </li>
              ))}
            </ul>
          )}
        {update && (
          <div className="mt-4 flex flex-wrap items-center gap-3 border-t border-border pt-4 text-sm">
            <span className="flex-1">A new version of DayOra is ready.</span>
            <Button size="sm" onClick={update}>Reload</Button>
          </div>
        )}
      </Card>
    </div>
  );
}
