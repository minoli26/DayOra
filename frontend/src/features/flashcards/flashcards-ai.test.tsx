import { fireEvent, screen, waitFor } from '@testing-library/react';
import { mockFetch, renderWithProviders } from '@/test/utils';
import { GenerateCardsModal } from './components/GenerateCardsModal';
import { ReviewHero } from './components/ReviewHero';
import { DueCardsWidget } from './widgets/DueCardsWidget';
import type { Deck } from './api';

afterEach(() => vi.restoreAllMocks());

const deck: Deck = { id: 'd1', module: { id: 'm1', code: 'IT2030', name: 'DSA', color: '#000' }, name: 'DSA', description: null, totalCards: 1, dueCards: 0, newCards: 0 };
const days = Array.from({ length: 7 }, (_, i) => ({ date: `2026-12-${23 + i}`, due: i === 0 ? 12 : i }));

describe('cards from notes (E13-02)', () => {
  it('suggests cards, lets you edit and untick them, then saves only the kept ones', async () => {
    let saved: unknown;
    mockFetch((url, init) => {
      if (url.includes('/indexes')) return [200, [{ materialId: 'mat1', status: 'READY', pages: 4, chunks: 2, error: null, indexedAt: null }]];
      if (url.includes('/api/materials')) return [200, [{ id: 'mat1', title: 'Lecture 06' }]];
      if (url.endsWith('/suggestions')) return [200, { ai: false, cards: [
        { front: 'What is a heap?', back: 'A complete binary tree.', source: { materialId: 'mat1', title: 'Lecture 06', page: 3 }, duplicate: false },
        { front: 'What is a hash table?', back: 'Maps keys to values.', source: { materialId: 'mat1', title: 'Lecture 06', page: 4 }, duplicate: false },
        { front: 'What is a tree?', back: 'Nodes and edges.', source: { materialId: 'mat1', title: 'Lecture 06', page: 1 }, duplicate: true },
      ] }];
      if (url.endsWith('/cards/batch')) { saved = JSON.parse(String(init?.body)); return [201, { created: 1, skipped: 0 }]; }
      return [200, []];
    });
    renderWithProviders(<GenerateCardsModal deck={deck} open onClose={() => {}} />);
    fireEvent.click(await screen.findByRole('button', { name: /Lecture 06/ }));
    fireEvent.click(screen.getByRole('button', { name: 'Suggest cards' }));
    expect(await screen.findByText('Already in deck')).toBeInTheDocument();
    expect(screen.getByRole('checkbox', { name: 'Keep card 3' })).not.toBeChecked();
    fireEvent.change(screen.getAllByLabelText('Back')[0], { target: { value: 'My words' } });
    fireEvent.click(screen.getByRole('checkbox', { name: 'Keep card 2' }));
    fireEvent.click(screen.getByRole('button', { name: 'Save 1 card' }));
    await waitFor(() => expect(saved).toEqual({ cards: [{ front: 'What is a heap?', back: 'My words' }] }));
  });
});

describe('due reviews (E13-04)', () => {
  it('shows due cards for the week and plans a review in a free slot', async () => {
    let planned = false;
    mockFetch((url, init) => {
      if (url.endsWith('/review-session') && init?.method === 'POST') { planned = true; return [200, { created: true, dueCards: 12, minutes: 10, session: {} }]; }
      return [200, { due: 12, decks: [], nextDays: days, planned: planned ? { id: 's', title: 'Flashcard review', plannedStart: '2026-12-23T12:30:00Z', plannedEnd: '2026-12-23T12:40:00Z', plannedMinutes: 10 } : null }];
    });
    renderWithProviders(<ReviewHero />);
    expect(await screen.findByRole('button', { name: /Plan a review in my free time/ })).toBeInTheDocument();
    expect(screen.getByRole('region', { name: 'Reviews due' })).toHaveTextContent('12cards');
    expect(screen.getByLabelText('Cards due in the next 7 days')).toHaveTextContent('Today');
    fireEvent.click(screen.getByRole('button', { name: /Plan a review in my free time/ }));
    expect(await screen.findByText(/Review planned/)).toBeInTheDocument();
    expect(screen.getByText(/10 min/)).toBeInTheDocument();
  });

  it('Today widget shows the "X due" badge', async () => {
    mockFetch(() => [200, { due: 7, decks: [], nextDays: days, planned: null }]);
    renderWithProviders(<DueCardsWidget />);
    expect(await screen.findByText('7 due')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Plan it/ })).toBeInTheDocument();
  });
});
