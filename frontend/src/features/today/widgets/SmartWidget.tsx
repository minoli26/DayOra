import { Link } from 'react-router-dom';
import { ChevronRight, CircleCheck, Lightbulb, OctagonAlert, Sparkles, TriangleAlert, Wallet, type LucideIcon } from 'lucide-react';
import { Card, CardHeader } from '@/components/ui';
import { cn } from '@/lib/cn';
import type { SmartCard, SmartTone } from '../api';
import { useToday } from '../hooks';

/** Colour, icon and a short word that says how urgent a card is, so colour is never the only sign. */
const TONES: Record<SmartTone, { label: string; icon: LucideIcon; box: string; tile: string; text: string }> = {
  DANGER: { label: 'Act now', icon: OctagonAlert, box: 'border-danger/30 from-danger/15 to-danger/5', tile: 'bg-danger/15 text-danger', text: 'text-danger' },
  WARNING: { label: 'Needs attention', icon: TriangleAlert, box: 'border-warning/30 from-warning/15 to-warning/5', tile: 'bg-warning/15 text-warning', text: 'text-warning' },
  GOOD: { label: 'On track', icon: CircleCheck, box: 'border-success/30 from-success/15 to-success/5', tile: 'bg-success/15 text-success', text: 'text-success' },
  NEUTRAL: { label: 'Good to know', icon: Lightbulb, box: 'border-brand/25 from-brand/10 to-brand-2/5', tile: 'bg-brand/15 text-brand', text: 'text-brand' },
};

/** An insight card opens its own insight, not just the list. */
const target = (card: SmartCard) => (card.id.startsWith('insight-') ? `${card.link}?open=${card.id.slice('insight-'.length)}` : card.link);

/** Only the headline: the advice and its reason are on the page behind the card. */
function SmartTile({ card }: { card: SmartCard }) {
  const tone = TONES[card.tone];
  const Icon = card.link === '/safe-to-spend' ? Wallet : tone.icon;
  return (
    <Link to={target(card)} className={cn('group flex h-full items-center gap-3 rounded-2xl border bg-gradient-to-br p-3.5 transition hover:-translate-y-0.5 hover:shadow-md', tone.box)}>
      <span className={cn('flex h-11 w-11 shrink-0 items-center justify-center rounded-xl', tone.tile)}><Icon className="h-5 w-5" aria-hidden /></span>
      <span className="min-w-0 flex-1">
        <span className={cn('block text-xs font-bold', tone.text)}>{tone.label}</span>
        <span className="block font-semibold leading-snug">{card.title}{card.value && <>: <b className="whitespace-nowrap font-extrabold">{card.value}</b></>}</span>
      </span>
      <ChevronRight className={cn('h-5 w-5 shrink-0 transition-transform group-hover:translate-x-0.5', tone.text)} aria-hidden />
    </Link>
  );
}

/**
 * Cards from the smart features that are switched on (E20-05). The page behind a card says why it is shown. Without any smart
 * feature the widget renders nothing and the dashboard closes the gap.
 */
export function SmartWidget() {
  const { data } = useToday();
  const cards = data?.smart ?? [];
  if (cards.length === 0) return null;
  return (
    <Card>
      <CardHeader title="For you" subtitle="Click a card to see why and what to do" icon={<Sparkles className="h-5 w-5" />}
        action={<Link to="/insights" className="shrink-0 text-sm font-semibold text-brand hover:underline">All insights</Link>} />
      <ul className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
        {cards.map((c) => <li key={c.id}><SmartTile card={c} /></li>)}
      </ul>
    </Card>
  );
}
