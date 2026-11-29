import { screen } from '@testing-library/react';
import { renderWithProviders } from '@/test/utils';
import { compactRs, granularityFor, heatColor, periodRange } from './utils';
import { HeatmapGrid } from './components/HeatmapGrid';
import type { Heatmap } from './api';

describe('reports', () => {
  const today = new Date(2026, 10, 28);

  it('computes preset periods', () => {
    expect(periodRange('this-month', today)).toEqual({ from: '2026-11-01', to: '2026-11-28' });
    expect(periodRange('last-month', today)).toEqual({ from: '2026-10-01', to: '2026-10-31' });
    expect(periodRange('last-3-months', today)).toEqual({ from: '2026-09-01', to: '2026-11-28' });
  });

  it('uses daily points for short ranges and monthly for long ones', () => {
    expect(granularityFor('2026-11-01', '2026-11-28')).toBe('DAY');
    expect(granularityFor('2026-06-01', '2026-11-28')).toBe('MONTH');
  });

  it('scales heat colours and compacts axis labels', () => {
    expect(heatColor(0, 100)).toBe('rgb(var(--surface-2))');
    expect(heatColor(100, 100)).toBe('rgb(var(--brand) / 1)');
    expect(heatColor(10, 100)).toBe('rgb(var(--brand) / 0.18)');
    expect(compactRs(1200)).toBe('1.2k');
    expect(compactRs(45000)).toBe('45k');
  });

  it('renders a 7 x 24 heatmap with accessible cell labels', () => {
    const cells = [];
    for (let d = 1; d <= 7; d++) for (let h = 0; h < 24; h++) cells.push({ dayOfWeek: d, hour: h, amount: d === 1 && h === 13 ? 600 : 0, count: d === 1 && h === 13 ? 1 : 0 });
    const data: Heatmap = { from: '2026-11-01', to: '2026-11-28', categoryId: null, max: 600, cells, busiestSlot: 'Monday 13:00-14:00' };
    renderWithProviders(<HeatmapGrid data={data} />);
    expect(screen.getAllByRole('gridcell')).toHaveLength(168);
    expect(screen.getByLabelText('Mon 13:00 - Rs. 600 (1 expenses)')).toBeInTheDocument();
  });
});
