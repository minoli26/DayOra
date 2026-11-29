/** Formatting helpers. Currency defaults to Sri Lankan Rupees (Rs.). */

const numberFmt = new Intl.NumberFormat('en-LK', { maximumFractionDigits: 2, minimumFractionDigits: 0 });
const wholeFmt = new Intl.NumberFormat('en-LK', { maximumFractionDigits: 0 });

export function toNumber(value: number | string | null | undefined): number {
  if (value === null || value === undefined || value === '') return 0;
  return typeof value === 'number' ? value : Number(value);
}

/** Rs. 1,250 / Rs. 1,250.50 / -Rs. 300 */
export function formatLKR(value: number | string | null | undefined, opts: { whole?: boolean } = {}): string {
  const n = toNumber(value);
  const text = (opts.whole ? wholeFmt : numberFmt).format(Math.abs(n));
  return `${n < 0 ? '-' : ''}Rs. ${text}`;
}

export function formatPercent(value: number | string | null | undefined, digits = 0): string {
  return `${toNumber(value).toFixed(digits)}%`;
}

/** yyyy-mm-dd in local time (what date inputs and the API expect). */
export function isoDate(d: Date = new Date()): string {
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${y}-${m}-${day}`;
}

export function parseIsoDate(s: string): Date {
  const [y, m, d] = s.split('-').map(Number);
  return new Date(y, m - 1, d);
}

export function formatDate(value: string | Date, opts: Intl.DateTimeFormatOptions = { day: 'numeric', month: 'short', year: 'numeric' }): string {
  const d = typeof value === 'string' ? (value.length === 10 ? parseIsoDate(value) : new Date(value)) : value;
  return d.toLocaleDateString('en-GB', opts);
}

export function formatTime(value: string | Date): string {
  const d = typeof value === 'string' ? new Date(value) : value;
  return d.toLocaleTimeString('en-GB', { hour: '2-digit', minute: '2-digit' });
}

/** "Today", "Yesterday" or "Sat, 28 Nov". */
export function dayLabel(iso: string, today: Date = new Date()): string {
  const t = isoDate(today);
  const y = new Date(today);
  y.setDate(today.getDate() - 1);
  if (iso === t) return 'Today';
  if (iso === isoDate(y)) return 'Yesterday';
  return formatDate(iso, { weekday: 'short', day: 'numeric', month: 'short' });
}

export function startOfMonth(d: Date = new Date()): string {
  return isoDate(new Date(d.getFullYear(), d.getMonth(), 1));
}

/** Converts a value from <input type="datetime-local"> to an ISO instant. */
export function localInputToIso(value: string): string {
  return new Date(value).toISOString();
}

/** Converts an ISO instant to the value <input type="datetime-local"> expects. */
export function isoToLocalInput(value: string | Date = new Date()): string {
  const d = typeof value === 'string' ? new Date(value) : value;
  return `${isoDate(d)}T${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`;
}
