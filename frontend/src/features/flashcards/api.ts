import { api } from '@/lib/api';
import type { PresignedUpload } from '@/features/transactions/api';

export type Rating = 'AGAIN' | 'HARD' | 'GOOD' | 'EASY';

export interface Deck {
  id: string;
  module: { id: string; code: string; name: string; color: string } | null;
  name: string;
  description: string | null;
  totalCards: number;
  dueCards: number;
  newCards: number;
}

export interface Flashcard {
  id: string;
  deckId: string;
  front: string;
  back: string;
  imageUrl: string | null;
  easeFactor: number;
  intervalDays: number;
  repetitions: number;
  dueDate: string;
  lastReviewedAt: string | null;
}

export interface DeckRequest { name: string; moduleId?: string; description?: string }
export interface CardRequest { front: string; back: string }

/** E13-02 a card suggested from lecture notes, not saved yet. */
export interface CardSuggestion {
  front: string;
  back: string;
  source: { materialId: string; title: string; page: number } | null;
  duplicate: boolean;
}
export interface DueDeck { deckId: string; name: string; moduleId: string | null; due: number }
export interface PlannedSession { id: string; title: string; plannedStart: string; plannedEnd: string; plannedMinutes: number }
export interface ReviewOverview { due: number; decks: DueDeck[]; nextDays: { date: string; due: number }[]; planned: PlannedSession | null }

export const reviewsKey = ['flashcards', 'reviews'] as const;

export const flashcardApi = {
  suggest: (deckId: string, req: { materialIds?: string[]; topic?: string; count?: number }) =>
    api<{ ai: boolean; cards: CardSuggestion[] }>(`/api/decks/${deckId}/suggestions`, { method: 'POST', body: req }),
  saveBatch: (deckId: string, cards: CardRequest[]) =>
    api<{ created: number; skipped: number }>(`/api/decks/${deckId}/cards/batch`, { method: 'POST', body: { cards } }),
  reviews: () => api<ReviewOverview>('/api/flashcards/reviews'),
  planReview: () => api<{ created: boolean; dueCards: number; minutes: number; session: PlannedSession }>('/api/flashcards/review-session', { method: 'POST' }),
  decks: (moduleId?: string) => api<Deck[]>('/api/decks', { query: { moduleId } }),
  deck: (id: string) => api<Deck>(`/api/decks/${id}`),
  createDeck: (req: DeckRequest) => api<Deck>('/api/decks', { method: 'POST', body: req }),
  updateDeck: (id: string, req: DeckRequest) => api<Deck>(`/api/decks/${id}`, { method: 'PUT', body: req }),
  removeDeck: (id: string) => api<void>(`/api/decks/${id}`, { method: 'DELETE' }),
  cards: (deckId: string) => api<Flashcard[]>(`/api/decks/${deckId}/cards`),
  addCard: (deckId: string, req: CardRequest) => api<Flashcard>(`/api/decks/${deckId}/cards`, { method: 'POST', body: req }),
  updateCard: (id: string, req: CardRequest) => api<Flashcard>(`/api/flashcards/${id}`, { method: 'PUT', body: req }),
  removeCard: (id: string) => api<void>(`/api/flashcards/${id}`, { method: 'DELETE' }),
  imageUploadUrl: (id: string, file: File) => api<PresignedUpload>(`/api/flashcards/${id}/image/upload-url`, { method: 'POST', body: { fileName: file.name, contentType: file.type, size: file.size } }),
  attachImage: (id: string, key: string | null) => api<Flashcard>(`/api/flashcards/${id}/image`, { method: 'PUT', body: { key } }),
  due: (deckId: string) => api<Flashcard[]>(`/api/decks/${deckId}/review`),
  review: (id: string, rating: Rating) => api<Flashcard>(`/api/flashcards/${id}/review`, { method: 'POST', body: { rating } }),
  dueCount: () => api<{ due: number }>('/api/flashcards/due-count'),
};

export const QUALITY: Record<Rating, number> = { AGAIN: 0, HARD: 3, GOOD: 4, EASY: 5 };
export const RATING_LABEL: Record<Rating, string> = { AGAIN: 'Again', HARD: 'Hard', GOOD: 'Good', EASY: 'Easy' };

/** SM-2, same rules as the server (E13-03): returns the next interval in days and the new ease factor. */
export function sm2(card: { easeFactor: number; intervalDays: number; repetitions: number }, rating: Rating) {
  const q = QUALITY[rating];
  let repetitions: number;
  let interval: number;
  if (q < 3) {
    repetitions = 0;
    interval = 1;
  } else {
    interval = card.repetitions === 0 ? 1 : card.repetitions === 1 ? 6 : Math.round(card.intervalDays * card.easeFactor);
    repetitions = card.repetitions + 1;
  }
  const ef = Math.max(1.3, card.easeFactor + (0.1 - (5 - q) * (0.08 + (5 - q) * 0.02)));
  return { intervalDays: interval, repetitions, easeFactor: Math.round(ef * 100) / 100 };
}

export function intervalLabel(days: number): string {
  if (days < 30) return `${days} day${days === 1 ? '' : 's'}`;
  if (days < 365) return `${Math.round(days / 30)} mo`;
  return `${(days / 365).toFixed(1)} yr`;
}
