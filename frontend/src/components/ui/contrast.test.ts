/// <reference types="node" />
import { readFileSync } from 'node:fs';
import { describe, expect, it } from 'vitest';

type Rgb = number[];
const css = readFileSync('src/index.css', 'utf8');

function tokens(selector: string): Record<string, Rgb> {
  const block = css.slice(css.indexOf(`${selector} {`)).split('}')[0];
  return Object.fromEntries([...block.matchAll(/--([\w-]+):\s*(\d+) (\d+) (\d+);/g)].map((m) => [m[1], [+m[2], +m[3], +m[4]]]));
}
const luminance = (c: Rgb) => {
  const [r, g, b] = c.map((v) => v / 255).map((v) => (v <= 0.04045 ? v / 12.92 : ((v + 0.055) / 1.055) ** 2.4));
  return 0.2126 * r + 0.7152 * g + 0.0722 * b;
};
const contrast = (a: Rgb, b: Rgb) => {
  const [hi, lo] = [luminance(a), luminance(b)].sort((x, y) => y - x);
  return (hi + 0.05) / (lo + 0.05);
};
const tint = (c: Rgb, on: Rgb, alpha: number) => c.map((v, i) => v * alpha + on[i] * (1 - alpha));

/** WCAG 2.1 AA: 4.5 : 1 for normal text (E29-06). Reads the real theme tokens, so a colour change can't break it unnoticed. */
describe.each([['light', ':root'], ['dark', '.dark']])('%s theme contrast', (theme, selector) => {
  const t = tokens(selector);
  const pairs: [string, Rgb, Rgb][] = [
    ...['fg', 'muted', 'brand', 'accent', 'success', 'warning', 'danger'].flatMap((name): [string, Rgb, Rgb][] => [
      [`${name} on surface`, t[name], t.surface],
      [`${name} on page`, t[name], t.bg],
      [`${name} on surface-2`, t[name], t['surface-2']],
    ]),
    // badges and icon chips: coloured text on a 10% tint of the same colour
    ...['brand', 'success', 'warning', 'danger'].map((name): [string, Rgb, Rgb] => [`${name} badge`, t[name], tint(t[name], t.surface, 0.1)]),
    ['button start', t['brand-fg'], t.brand],
    ['button end', t['brand-fg'], t['brand-2']],
    ['danger button', theme === 'dark' ? [2, 6, 23] : [255, 255, 255], t.danger],
  ];
  it.each(pairs)('%s', (_name, text, background) => {
    expect(contrast(text, background)).toBeGreaterThanOrEqual(4.5);
  });
});
