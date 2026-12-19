import { useEffect, useState, type ReactNode } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { Wallet, X } from 'lucide-react';
import { EXPENSE_ADDED } from '@/features/transactions/api';
import { formatLKR } from '@/lib/format';
import { cashFlowApi, type SafeToSpend } from '../api';

/** Shows the new daily limit for a few seconds after an expense was added (E22-02). */
export function ExpenseNotice({ children }: { children: ReactNode }) {
  const qc = useQueryClient();
  const [limit, setLimit] = useState<SafeToSpend | null>(null);

  useEffect(() => {
    const show = () => {
      void qc.fetchQuery({ queryKey: ['safe-to-spend', 'limit'], queryFn: cashFlowApi.safeToSpend, staleTime: 0 })
        .then(setLimit)
        .catch(() => undefined); // the expense itself is saved, so there is nothing to report
    };
    window.addEventListener(EXPENSE_ADDED, show);
    return () => window.removeEventListener(EXPENSE_ADDED, show);
  }, [qc]);

  useEffect(() => {
    if (!limit) return undefined;
    const t = window.setTimeout(() => setLimit(null), 6000);
    return () => window.clearTimeout(t);
  }, [limit]);

  const short = limit !== null && Number(limit.shortfall) > 0;
  return (
    <>
      {children}
      <div role="status" className="pointer-events-none fixed right-4 top-20 z-50 w-[min(22rem,calc(100vw-2rem))]">
        {limit && (
          <div className="card pointer-events-auto flex items-start gap-3 p-4 shadow-lg">
            <Wallet className={short ? 'mt-0.5 h-4 w-4 shrink-0 text-danger' : 'mt-0.5 h-4 w-4 shrink-0 text-brand'} aria-hidden />
            <div className="min-w-0 flex-1">
              <p className="text-sm font-semibold">
                {short ? `You are ${formatLKR(limit.shortfall)} short` : `Safe to spend: ${formatLKR(limit.perDay)} a day`}
              </p>
              <p className="text-xs text-muted">Expense saved. {formatLKR(limit.spentToday)} spent today.</p>
            </div>
            <button type="button" aria-label="Dismiss" onClick={() => setLimit(null)} className="text-muted hover:text-fg"><X className="h-4 w-4" /></button>
          </div>
        )}
      </div>
    </>
  );
}
