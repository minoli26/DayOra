import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { Route, Routes } from 'react-router-dom';
import { renderWithProviders, mockFetch } from '@/test/utils';
import { intervalLabel, sm2, type Flashcard } from './api';
import { ReviewPage } from './pages/ReviewPage';

afterEach(() => vi.restoreAllMocks());

const fresh = { easeFactor: 2.5, intervalDays: 0, repetitions: 0 };

describe('flashcards - SM-2', () => {
  it('Good gives 1, 6, 15, 38 days with the ease factor unchanged', () => {
    let c = fresh;
    const intervals: number[] = [];
    for (let i = 0; i < 4; i++) {
      c = sm2(c, 'GOOD');
      intervals.push(c.intervalDays);
    }
    expect(intervals).toEqual([1, 6, 15, 38]);
    expect(c.easeFactor).toBe(2.5);
  });

  it('Again resets the card and lowers the ease, never below 1.3', () => {
    const r = sm2({ easeFactor: 2.5, intervalDays: 15, repetitions: 3 }, 'AGAIN');
    expect(r).toEqual({ intervalDays: 1, repetitions: 0, easeFactor: 1.7 });
    expect(sm2({ easeFactor: 1.3, intervalDays: 1, repetitions: 0 }, 'AGAIN').easeFactor).toBe(1.3);
    expect(sm2({ easeFactor: 2.5, intervalDays: 6, repetitions: 2 }, 'EASY').easeFactor).toBe(2.6);
    expect(sm2({ easeFactor: 2.5, intervalDays: 6, repetitions: 2 }, 'HARD').easeFactor).toBe(2.36);
  });

  it('labels intervals', () => {
    expect(intervalLabel(1)).toBe('1 day');
    expect(intervalLabel(38)).toBe('1 mo');
    expect(intervalLabel(400)).toBe('1.1 yr');
  });

  it('review flips the card and posts the rating', async () => {
    const card: Flashcard = { id: 'c1', deckId: 'd', front: 'What is SOLID?', back: 'Five design principles', imageUrl: null, easeFactor: 2.5, intervalDays: 6, repetitions: 2, dueDate: '2026-12-14', lastReviewedAt: null };
    const fetch = mockFetch((url) => (url.includes('/review') && !url.includes('/flashcards/c1') ? [200, [card]] : [200, { ...card, intervalDays: 15 }]));
    renderWithProviders(<Routes><Route path="/flashcards/:id/review" element={<ReviewPage />} /></Routes>, { route: '/flashcards/d/review' });
    expect(await screen.findByText('What is SOLID?')).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Show answer' }));
    expect(screen.getByText('Five design principles')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Good 15 days/ })).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: /Good/ }));
    await waitFor(() => expect(screen.getByText('Review done')).toBeInTheDocument());
    const post = fetch.mock.calls.find(([u]) => String(u).includes('/api/flashcards/c1/review'));
    expect(JSON.parse(String(post?.[1]?.body))).toEqual({ rating: 'GOOD' });
  });
});
