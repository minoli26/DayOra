import { DIMENSIONS, ORDER, type DimensionScore, type Weights } from '../api';

const pct = (v: number) => `${Math.round(v * 100)}%`;

/** E26-01 each dimension with the parts it is made of. */
export function DimensionCards({ dims, weights }: { dims: DimensionScore[]; weights: Weights }) {
  return (
    <div className="mb-6 grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
      {ORDER.map((key) => {
        const meta = DIMENSIONS[key];
        const d = dims.find((x) => x.dimension === key);
        const Icon = meta.icon;
        return (
          <article key={key} aria-label={meta.label} className="card relative overflow-hidden p-5">
            <div className="absolute inset-x-0 top-0 h-1" style={{ background: meta.color }} aria-hidden />
            <div className="flex items-start justify-between gap-3">
              <div className={`grid h-10 w-10 place-items-center rounded-xl ${meta.soft}`}><Icon className="h-5 w-5" aria-hidden /></div>
              <span className="rounded-full bg-surface-2 px-2 py-0.5 text-[11px] font-semibold text-muted">weight {weights[meta.key]}%</span>
            </div>
            <p className="mt-3 text-sm font-medium text-muted">{meta.label}</p>
            <p className="text-3xl font-extrabold">{d?.score ?? '–'}<span className="text-sm font-medium text-muted">{d?.score != null ? ' /100' : ''}</span></p>
            <div className="mt-2 h-2 overflow-hidden rounded-full bg-surface-2">
              <div className="h-full rounded-full transition-all" style={{ width: `${d?.score ?? 0}%`, background: meta.color }} />
            </div>
            {d && d.parts.length > 0 ? (
              <ul className="mt-4 space-y-1.5 text-sm">
                {d.parts.map((p) => (
                  <li key={p.name} className="flex justify-between gap-2">
                    <span className="text-muted">{p.name}</span><span className="font-semibold">{pct(p.value)}</span>
                  </li>
                ))}
              </ul>
            ) : (
              <p className="mt-4 text-sm text-muted">No data this week yet, so it is left out of the score.</p>
            )}
          </article>
        );
      })}
    </div>
  );
}
