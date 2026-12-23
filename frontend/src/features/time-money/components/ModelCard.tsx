import { FlaskConical } from 'lucide-react';
import { Badge, Card, CardHeader, EmptyState } from '@/components/ui';
import { formatLKR } from '@/lib/format';
import type { SpendingModel } from '../api';

/** E25-03 the linear regression, and how it did on weeks it had not seen. */
export function ModelCard({ model }: { model: SpendingModel | null }) {
  return (
    <Card>
      <CardHeader title="Spending prediction" subtitle="Linear regression: weekly spending from weekly busyness" icon={<FlaskConical className="h-5 w-5" />} />
      {!model ? (
        <EmptyState icon={<FlaskConical className="h-6 w-6" />} title="Needs six complete weeks" description="The model starts once there are at least six weeks of expenses." />
      ) : (
        <div className="space-y-4">
          <p className="rounded-2xl bg-gradient-to-r from-indigo-50 to-violet-50 p-4 text-sm dark:from-indigo-950/40 dark:to-violet-950/30">
            spending ≈ <strong>{formatLKR(model.intercept)}</strong> + <strong>{formatLKR(model.perPoint)}</strong> × busyness
            <span className="mt-1 block text-xs text-muted">Each extra point of weekly busyness adds about {formatLKR(model.perPoint)}. Fitted on {model.weeks} weeks, R² = {model.r2.toFixed(2)}.</span>
          </p>
          {model.evaluation ? (
            <dl className="grid grid-cols-2 gap-3 text-center">
              <div className="rounded-2xl border border-border/70 p-3">
                <dt className="text-xs text-muted">Model error (MAE)</dt>
                <dd className="text-xl font-extrabold">{formatLKR(model.evaluation.mae)}</dd>
              </div>
              <div className="rounded-2xl border border-border/70 p-3">
                <dt className="text-xs text-muted">Guessing the average</dt>
                <dd className="text-xl font-extrabold">{formatLKR(model.evaluation.baselineMae)}</dd>
              </div>
              <div className="col-span-2 flex flex-wrap items-center justify-center gap-2 text-xs text-muted">
                <Badge tone={model.evaluation.beatsBaseline ? 'success' : 'warning'}>{model.evaluation.beatsBaseline ? 'Better than the average' : 'Not better than the average yet'}</Badge>
                Trained on {model.evaluation.trainWeeks} weeks, tested on the last {model.evaluation.testWeeks}.
              </div>
            </dl>
          ) : <p className="text-sm text-muted">The hold-out test needs ten complete weeks.</p>}
        </div>
      )}
    </Card>
  );
}
