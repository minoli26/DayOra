import { dayLabel, formatLKR, formatPercent, isoDate, isoToLocalInput, startOfMonth } from './format';

describe('format helpers', () => {
  it('formats rupees', () => {
    expect(formatLKR(1250)).toBe('Rs. 1,250');
    expect(formatLKR('80.5')).toBe('Rs. 80.5');
    expect(formatLKR(-300)).toBe('-Rs. 300');
    expect(formatLKR(1234.56, { whole: true })).toBe('Rs. 1,235');
    expect(formatLKR(null)).toBe('Rs. 0');
  });

  it('formats percentages', () => {
    expect(formatPercent(62.456, 1)).toBe('62.5%');
  });

  it('builds local iso dates', () => {
    const d = new Date(2026, 10, 28, 23, 30);
    expect(isoDate(d)).toBe('2026-11-28');
    expect(startOfMonth(d)).toBe('2026-11-01');
    expect(isoToLocalInput(d)).toBe('2026-11-28T23:30');
  });

  it('labels days relative to today', () => {
    const today = new Date(2026, 10, 28);
    expect(dayLabel('2026-11-28', today)).toBe('Today');
    expect(dayLabel('2026-11-27', today)).toBe('Yesterday');
    expect(dayLabel('2026-11-20', today)).toContain('20');
  });
});
