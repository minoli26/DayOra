import { PageHeader } from '@/components/ui';
import { DeckGrid } from '../components/DeckGrid';
import { ReviewHero } from '../components/ReviewHero';

/** E13-01 decks, E13-04 due reviews planned into free time. */
export function DecksPage() {
  return (
    <div>
      <PageHeader title="Flashcards" description="Review a few cards when they are due. Cards you know come back later, hard ones sooner, so you remember more with less time. Make cards from your lecture notes in any deck." />
      <ReviewHero />
      <DeckGrid />
    </div>
  );
}
