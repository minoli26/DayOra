import { RefreshCw, Sparkles } from 'lucide-react';
import { Button } from '@/components/ui';
import { usePwaStore } from '../pwa';

/**
 * The app is kept on the device for offline use, so a new version only starts after a reload. This tells the user
 * on every page instead of only on the App and offline page.
 */
export function UpdateBanner() {
  const update = usePwaStore((s) => s.update);
  if (!update) return null;
  return (
    <div role="status" className="fixed inset-x-3 bottom-24 z-50 mx-auto flex max-w-md animate-fade-in items-center gap-3 rounded-2xl border border-brand/30 bg-surface p-3 shadow-pop md:bottom-6">
      <span className="gradient-brand grid h-9 w-9 shrink-0 place-items-center rounded-xl text-white"><Sparkles className="h-4 w-4" aria-hidden /></span>
      <p className="min-w-0 flex-1 text-sm"><span className="font-semibold">A new version of DayOra is ready.</span> Reload to use it.</p>
      <Button size="sm" icon={<RefreshCw className="h-4 w-4" />} onClick={update}>Reload</Button>
    </div>
  );
}
