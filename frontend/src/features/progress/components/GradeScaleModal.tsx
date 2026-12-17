import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Plus, Trash2 } from 'lucide-react';
import { Button, ErrorBanner, Modal } from '@/components/ui';
import { progressApi, type GradeBand } from '../api';

/** Edit the grade scale your university uses (E14-02). */
export function GradeScaleModal({ open, onClose }: { open: boolean; onClose: () => void }) {
  const qc = useQueryClient();
  const { data } = useQuery({ queryKey: ['progress', 'scale'], queryFn: progressApi.scale, enabled: open });
  const [rows, setRows] = useState<GradeBand[] | null>(null);
  const list = rows ?? data ?? [];
  const done = () => { qc.invalidateQueries({ queryKey: ['progress'] }); setRows(null); onClose(); };
  const save = useMutation({ mutationFn: () => progressApi.saveScale(list), onSuccess: done });
  const reset = useMutation({ mutationFn: progressApi.resetScale, onSuccess: done });
  const set = (i: number, patch: Partial<GradeBand>) => setRows(list.map((r, j) => (j === i ? { ...r, ...patch } : r)));
  const valid = list.length > 0 && list.every((r) => r.letter.trim() && r.points >= 0 && r.points <= 4.5 && r.minMark >= 0 && r.minMark <= 100);
  return (
    <Modal open={open} onClose={() => { setRows(null); onClose(); }} title="Grade scale" description="Minimum mark and grade points for each letter."
           footer={<>
             <Button variant="ghost" className="mr-auto" onClick={() => reset.mutate()} loading={reset.isPending}>Reset to default</Button>
             <Button variant="secondary" onClick={() => { setRows(null); onClose(); }}>Cancel</Button>
             <Button onClick={() => save.mutate()} disabled={!valid} loading={save.isPending}>Save</Button>
           </>}>
      <ErrorBanner error={save.error ?? reset.error} />
      <table className="w-full text-sm">
        <thead><tr className="text-left text-xs text-muted"><th className="pb-2">Letter</th><th className="pb-2">From mark</th><th className="pb-2">Points</th><th /></tr></thead>
        <tbody>
          {list.map((r, i) => (
            <tr key={i}>
              <td className="pr-2 py-1"><input className="input h-9" aria-label={`Letter ${i + 1}`} value={r.letter} maxLength={4} onChange={(e) => set(i, { letter: e.target.value })} /></td>
              <td className="pr-2 py-1"><input className="input h-9" type="number" aria-label={`Minimum mark ${i + 1}`} min={0} max={100} value={r.minMark} onChange={(e) => set(i, { minMark: Number(e.target.value) })} /></td>
              <td className="pr-2 py-1"><input className="input h-9" type="number" aria-label={`Points ${i + 1}`} step="0.1" min={0} max={4.5} value={r.points} onChange={(e) => set(i, { points: Number(e.target.value) })} /></td>
              <td><Button size="icon" variant="ghost" aria-label={`Remove ${r.letter}`} onClick={() => setRows(list.filter((_, j) => j !== i))}><Trash2 className="h-4 w-4" /></Button></td>
            </tr>
          ))}
        </tbody>
      </table>
      <Button size="sm" variant="secondary" className="mt-2" icon={<Plus className="h-3.5 w-3.5" />} onClick={() => setRows([...list, { letter: '', minMark: 0, points: 0 }])}>Add grade</Button>
    </Modal>
  );
}
