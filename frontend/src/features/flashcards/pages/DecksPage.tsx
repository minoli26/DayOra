import { PageHeader } from '@/components/ui';
import { DeckGrid } from '../components/DeckGrid';

/** E13-01: flashcard decks. */
export function DecksPage() {
  return (
    <div>
      <PageHeader title="Flashcards" description="Review cards when they are due. Easy cards come back later, hard ones sooner (SM-2 spaced repetition)." />
      <DeckGrid />
    </div>
  );
}
