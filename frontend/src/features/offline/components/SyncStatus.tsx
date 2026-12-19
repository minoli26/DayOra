import { Link } from 'react-router-dom';
import { AlertTriangle, CloudOff, RefreshCw } from 'lucide-react';
import { cn } from '@/lib/cn';
import { useOfflineStore } from '../store';

/** "Pending sync" indicator in the top bar (E28-03). Hidden while everything is saved on the server. */
export function SyncStatus() {
  const { online: deviceOnline, reachable, syncing, pending, notices } = useOfflineStore();
  const online = deviceOnline && reachable;
  const failed = pending.filter((c) => c.error).length;
  const attention = failed > 0 || notices.length > 0;
  const text = syncing ? 'Syncing'
    : failed > 0 ? `${failed} not saved`
    : pending.length > 0 ? `${pending.length} pending sync`
    : notices.length > 0 ? 'Sync result'
    : online ? null : 'Offline';
  const Icon = attention ? AlertTriangle : online ? RefreshCw : CloudOff;
  return (
    <div role="status">
      {text && (
        <Link to="/offline" className={cn('inline-flex h-9 items-center gap-1.5 whitespace-nowrap rounded-xl border px-2.5 text-xs font-semibold',
          attention ? 'border-danger/40 text-danger' : 'border-border text-fg')}>
          <Icon className={cn('h-4 w-4', syncing && 'animate-spin')} aria-hidden />
          {text}
        </Link>
      )}
    </div>
  );
}
