/** Theme-aware colours for Recharts (reads the CSS variables). */
export function chartColors() {
  const css = getComputedStyle(document.documentElement);
  const rgb = (name: string) => `rgb(${css.getPropertyValue(name).trim().split(' ').join(',')})`;
  return {
    brand: rgb('--brand'),
    grid: rgb('--border'),
    muted: rgb('--muted'),
    danger: rgb('--danger'),
    success: rgb('--success'),
    warning: rgb('--warning'),
    surface: rgb('--surface'),
  };
}
