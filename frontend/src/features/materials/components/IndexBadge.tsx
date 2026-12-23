import { AlertTriangle, CheckCircle2, CircleDashed, Loader2 } from 'lucide-react';
import { Badge } from '@/components/ui';
import type { IndexInfo } from '../api';

/** E12-02 whether a file has been read for quizzes and "Ask my notes". */
export function IndexBadge({ info }: { info?: IndexInfo }) {
  const status = info?.status ?? 'NONE';
  if (status === 'READY') {
    return (
      <Badge tone="success" className="whitespace-nowrap">
        <CheckCircle2 className="h-3 w-3" aria-hidden />Ready · {info!.pages} {info!.pages === 1 ? 'page' : 'pages'}
      </Badge>
    );
  }
  if (status === 'INDEXING' || status === 'PENDING') {
    return <Badge tone="brand" className="whitespace-nowrap"><Loader2 className="h-3 w-3 animate-spin" aria-hidden />Reading…</Badge>;
  }
  if (status === 'FAILED' || status === 'EMPTY') {
    return (
      <span title={info?.error ?? undefined}>
        <Badge tone="warning" className="whitespace-nowrap"><AlertTriangle className="h-3 w-3" aria-hidden />{status === 'EMPTY' ? 'No text' : 'Not read'}</Badge>
      </span>
    );
  }
  return <Badge className="whitespace-nowrap"><CircleDashed className="h-3 w-3" aria-hidden />Not indexed</Badge>;
}
