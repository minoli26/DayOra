import { FileText } from 'lucide-react';
import { materialsApi } from '@/features/materials/api';
import { pageLabel, type SourceRef } from '../api';

/** "Lecture 05 · p. 3": opens the file at that page (E12-04, E12-07 source shown). */
export function SourceChip({ source, label }: { source: SourceRef | null; label?: string }) {
  if (!source) return null;
  const text = `${label ? `${label} · ` : ''}${source.title}${source.page ? ` · ${pageLabel(source)}` : ''}`;
  const cls = 'inline-flex max-w-full items-center gap-1.5 rounded-full border border-indigo-500/25 bg-indigo-500/10 px-2.5 py-1 text-xs font-medium text-indigo-700 dark:text-indigo-300';
  if (!source.materialId) return <span className={cls}><FileText className="h-3.5 w-3.5 shrink-0" aria-hidden /><span className="truncate">{text}</span></span>;
  return (
    <button type="button" className={`${cls} transition hover:bg-indigo-500/20`} title="Open the file at this page"
            onClick={() => materialsApi.openAt(source.materialId!, source.page)}>
      <FileText className="h-3.5 w-3.5 shrink-0" aria-hidden /><span className="truncate">{text}</span>
    </button>
  );
}
