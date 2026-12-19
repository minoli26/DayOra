import type { FeatureModule } from '@/app/registry';
import { FixExpense } from './components/FixExpense';
import { TrendChart } from './components/TrendChart';

/** E23 Anomaly and pattern detection: extra content inside the insights of its rules. */
const analyticsModule: FeatureModule = {
  id: 'analytics',
  slots: {
    'insight.SPENDING_TREND': [{ id: 'trend-chart', label: 'Weekly spending', order: 10, component: TrendChart }],
    'insight.UNUSUAL_EXPENSE': [{ id: 'fix-expense', label: 'Correct the expense', order: 10, component: FixExpense }],
  },
};

export default analyticsModule;
