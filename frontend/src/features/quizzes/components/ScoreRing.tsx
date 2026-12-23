import { cn } from '@/lib/cn';
import { scoreTone } from '../api';

const STROKE = { success: 'stroke-success', warning: 'stroke-warning', danger: 'stroke-danger' };

/** Circular score from 0 to 100. `light` draws it on a dark gradient background. */
export function ScoreRing({ score, size = 72, light = false, label }: { score: number | null; size?: number; light?: boolean; label?: string }) {
  const r = (size - 10) / 2;
  const c = 2 * Math.PI * r;
  const value = score == null ? 0 : Math.max(0, Math.min(100, score));
  return (
    <div className="relative shrink-0" style={{ width: size, height: size }} role="img" aria-label={label ?? (score == null ? 'Not taken yet' : `Score ${Math.round(value)}%`)}>
      <svg width={size} height={size} className="-rotate-90">
        <circle cx={size / 2} cy={size / 2} r={r} fill="none" strokeWidth={8} className={light ? 'stroke-white/20' : 'stroke-border'} />
        {score != null && (
          <circle cx={size / 2} cy={size / 2} r={r} fill="none" strokeWidth={8} strokeLinecap="round"
                  strokeDasharray={c} strokeDashoffset={c * (1 - value / 100)}
                  className={cn('transition-[stroke-dashoffset] duration-700', light ? 'stroke-white' : STROKE[scoreTone(value)])} />
        )}
      </svg>
      <span className={cn('absolute inset-0 flex items-center justify-center font-extrabold tracking-tight', size >= 100 ? 'text-3xl' : 'text-base', light && 'text-white')}>
        {score == null ? '–' : `${Math.round(value)}%`}
      </span>
    </div>
  );
}
