import { Link } from 'react-router-dom';
import { ArrowRight, Lightbulb } from 'lucide-react';
import { DIMENSIONS, type Suggestion } from '../api';

/** E26-05 the weakest area with one practical step and why. */
export function WeakestBanner({ s }: { s: Suggestion }) {
  const d = DIMENSIONS[s.dimension];
  const Icon = d.icon;
  return (
    <section aria-label="Weakest area" className="card mb-6 flex flex-col gap-4 border-l-4 p-5 sm:flex-row sm:items-center" style={{ borderLeftColor: d.color }}>
      <div className={`grid h-12 w-12 shrink-0 place-items-center rounded-2xl ${d.soft}`}><Icon className="h-6 w-6" aria-hidden /></div>
      <div className="min-w-0 flex-1">
        <p className="flex items-center gap-1.5 text-xs font-semibold uppercase tracking-wide text-muted"><Lightbulb className="h-3.5 w-3.5" aria-hidden />Weakest area · {d.label} {s.score}</p>
        <h2 className="mt-1 text-lg font-bold">{s.title}</h2>
        <p className="text-sm text-muted">{s.reason}</p>
        <p className="mt-1 text-sm font-medium">{s.action}</p>
      </div>
      <Link to={s.link} className="gradient-brand inline-flex h-10 shrink-0 items-center gap-2 rounded-xl px-4 text-sm font-semibold text-brand-fg shadow-glow transition hover:brightness-110">Take a step <ArrowRight className="h-4 w-4" aria-hidden /></Link>
    </section>
  );
}
