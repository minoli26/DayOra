/**
 * Colours the user picks (modules, projects) can be very light, such as yellow. These helpers keep the hue and mix in
 * enough of the text colour to stay readable in light and dark mode (WCAG AA, E29-06).
 */

/** Text in a user colour on a normal card. */
export const textTint = (color?: string | null) =>
  color ? { color: `color-mix(in srgb, ${color} 50%, rgb(var(--fg)))` } : undefined;

/** Background in a user colour that carries white text. */
export const solidTint = (color: string) => `color-mix(in srgb, ${color} 60%, #0f172a)`;
