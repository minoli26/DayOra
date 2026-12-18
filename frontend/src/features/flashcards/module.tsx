import { Layers } from 'lucide-react';
import type { FeatureModule } from '@/app/registry';
import { DecksPage } from './pages/DecksPage';
import { DeckPage } from './pages/DeckPage';
import { ReviewPage } from './pages/ReviewPage';
import { ModuleFlashcardsTab } from './components/DeckGrid';
import { DueCardsWidget } from './widgets/DueCardsWidget';

/** E13 Study - flashcard decks with SM-2 spaced repetition. */
const flashcardsModule: FeatureModule = {
  id: 'flashcards',
  routes: [
    { path: 'flashcards', element: <DecksPage /> },
    { path: 'flashcards/:id', element: <DeckPage /> },
    { path: 'flashcards/:id/review', element: <ReviewPage /> },
  ],
  nav: [{ to: '/flashcards', label: 'Flashcards', description: 'Decks and spaced-repetition review', icon: Layers, order: 230, section: 'study' }],
  dashboardWidgets: [{ id: 'due-cards', order: 30, component: DueCardsWidget }],
  slots: { 'study.module.tabs': [{ id: 'flashcards', label: 'Flashcards', order: 40, component: ModuleFlashcardsTab }] },
};

export default flashcardsModule;
