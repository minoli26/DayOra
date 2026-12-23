import { fireEvent, screen, waitFor } from '@testing-library/react';
import { Route, Routes } from 'react-router-dom';
import { mockFetch, renderWithProviders } from '@/test/utils';
import { pageLabel, scoreTone, splitCitations } from './api';
import { TakeQuizPage } from './pages/TakeQuizPage';
import { QuizResultPage } from './pages/QuizResultPage';
import { AskNotesPage } from './pages/AskNotesPage';
import { WeakTopicsCard } from './components/WeakTopicsCard';
import { QuizGenerator } from './components/QuizGenerator';

afterEach(() => vi.restoreAllMocks());

const module = { id: 'm1', code: 'IT2040', name: 'Databases', color: '#6366f1' };
const source = { materialId: 'mat1', title: 'Lecture 05', page: 2 };
const quiz = {
  id: 'q1', module, title: 'IT2040 · Lecture 05', topic: null, difficulty: 'MEDIUM', generatedBy: 'LOCAL', questionCount: 2, createdAt: '2026-12-20T10:00:00Z',
  questions: [
    { id: 'a', seq: 0, kind: 'MCQ', prompt: 'Which key links two tables?', options: ['Primary key', 'Foreign key', 'Super key', 'Candidate key'], topic: 'Foreign key', source },
    { id: 'b', seq: 1, kind: 'SHORT', prompt: 'What is a transitive dependency?', options: null, topic: 'Transitive dependency', source },
  ],
};
const result = {
  id: 'r1', quizId: 'q1', title: quiz.title, module, correct: 1, total: 2, score: 50, completedAt: '2026-12-20T10:05:00Z', cardsCreated: 1, mistakesDeckId: 'd1',
  items: [
    { answerId: 'x1', questionId: 'a', seq: 0, kind: 'MCQ', prompt: 'Which key links two tables?', options: quiz.questions[0].options, correctIndex: 1, choiceIndex: 1,
      given: 'Foreign key', answer: 'Foreign key', explanation: 'A foreign key refers to the primary key of another table.', correct: true, markedBy: 'AUTO', feedback: null, topic: 'Foreign key', source },
    { answerId: 'x2', questionId: 'b', seq: 1, kind: 'SHORT', prompt: 'What is a transitive dependency?', options: null, correctIndex: null, choiceIndex: null,
      given: 'no idea', answer: 'A non-key column depending on another non-key column', explanation: null, correct: false, markedBy: 'KEYWORDS',
      feedback: 'Your answer has 0 of 4 key words.', topic: 'Transitive dependency', source },
  ],
};

describe('quiz helpers', () => {
  it('colours scores and labels pages', () => {
    expect(scoreTone(85)).toBe('success');
    expect(scoreTone(60)).toBe('warning');
    expect(scoreTone(20)).toBe('danger');
    expect(pageLabel({ page: 3 })).toBe('p. 3');
    expect(pageLabel({ pageFrom: 2, pageTo: 4 })).toBe('pp. 2-4');
  });

  it('splits citations out of an answer', () => {
    expect(splitCitations('A key [S1]. Also [S2][S3]')).toEqual(['A key ', { label: 'S1' }, '. Also ', { label: 'S2' }, { label: 'S3' }]);
  });
});

describe('taking a quiz (E12-05)', () => {
  it('answers each question and submits all answers', async () => {
    let body: unknown;
    mockFetch((url, init) => {
      if (url.endsWith('/attempts')) { body = JSON.parse(String(init?.body)); return [201, result]; }
      if (url.includes('/api/quiz-attempts/r1')) return [200, result];
      return [200, quiz];
    });
    renderWithProviders(<Routes><Route path="/quizzes/:id" element={<TakeQuizPage />} /><Route path="/quiz-results/:id" element={<QuizResultPage />} /></Routes>, { route: '/quizzes/q1' });
    expect(await screen.findByText('Which key links two tables?')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('radio', { name: /Foreign key/ }));
    fireEvent.click(screen.getByRole('button', { name: /Next/ }));
    fireEvent.change(screen.getByLabelText('Your answer'), { target: { value: 'no idea' } });
    fireEvent.click(screen.getByRole('button', { name: /Finish and grade/ }));
    await waitFor(() => expect(body).toEqual({ answers: [{ questionId: 'a', choiceIndex: 1 }, { questionId: 'b', text: 'no idea' }], aiMarking: true }));
    expect(await screen.findByText('1 of 2 correct')).toBeInTheDocument();
  });
});

describe('quiz results (E12-05, E12-06)', () => {
  it('shows score, model answer, source page, new flashcards and lets you self-mark', async () => {
    const calls: string[] = [];
    mockFetch((url, init) => {
      calls.push(`${init?.method ?? 'GET'} ${url}`);
      if (init?.method === 'PUT') return [200, { ...result, correct: 2, score: 100, cardsCreated: 0, items: result.items.map((i) => ({ ...i, correct: true, markedBy: i.kind === 'SHORT' ? 'SELF' : i.markedBy })) }];
      return [200, result];
    });
    renderWithProviders(<Routes><Route path="/quiz-results/:id" element={<QuizResultPage />} /></Routes>, { route: '/quiz-results/r1' });
    expect(await screen.findByText('1 of 2 correct')).toBeInTheDocument();
    expect(screen.getByText(/1 new flashcard from your mistakes/)).toBeInTheDocument();
    expect(screen.getByText('A non-key column depending on another non-key column')).toBeInTheDocument();
    expect(screen.getAllByText('Lecture 05 · p. 2').length).toBeGreaterThan(0);
    expect(screen.getByRole('link', { name: /Mistake flashcards/ })).toHaveAttribute('href', '/flashcards/d1');
    fireEvent.click(screen.getByRole('button', { name: /I was right/ }));
    await waitFor(() => expect(calls).toContain('PUT /api/quiz-answers/x2'));
    expect(await screen.findByText('2 of 2 correct')).toBeInTheDocument();
  });
});

describe('weak topics (E12-06)', () => {
  it('lists weak topics with accuracy and the page to re-read', async () => {
    mockFetch(() => [200, [{ topic: 'Transitive dependency', asked: 3, wrong: 2, accuracy: 0.333, lastSeen: '2026-12-20T10:05:00Z', source }]]);
    renderWithProviders(<WeakTopicsCard moduleId="m1" />);
    expect(await screen.findByText('Transitive dependency')).toBeInTheDocument();
    expect(screen.getByText('33% right')).toBeInTheDocument();
    expect(screen.getByText(/Re-read · Lecture 05 · p. 2/)).toBeInTheDocument();
  });
});

describe('quiz generator (E12-04)', () => {
  it('sends the chosen files, count and difficulty', async () => {
    let body: Record<string, unknown> | undefined;
    mockFetch((url, init) => {
      if (url.includes('/api/materials/indexes')) return [200, [{ materialId: 'mat1', status: 'READY', pages: 4, chunks: 3, error: null, indexedAt: null }, { materialId: 'mat2', status: 'FAILED', pages: 0, chunks: 0, error: 'x', indexedAt: null }]];
      if (url.includes('/api/materials')) return [200, [{ id: 'mat1', title: 'Lecture 05' }, { id: 'mat2', title: 'Scan' }]];
      if (url.endsWith('/api/quizzes') && init?.method === 'POST') { body = JSON.parse(String(init.body)); return [201, quiz]; }
      return [200, []];
    });
    renderWithProviders(<QuizGenerator moduleId="m1" />);
    fireEvent.click(await screen.findByRole('button', { name: 'Lecture 05' }));
    expect(screen.queryByRole('button', { name: 'Scan' })).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole('radio', { name: 'Hard' }));
    fireEvent.change(screen.getByLabelText(/Questions/), { target: { value: '12' } });
    fireEvent.click(screen.getByRole('button', { name: /Generate quiz/ }));
    await waitFor(() => expect(body).toMatchObject({ moduleId: 'm1', materialIds: ['mat1'], count: 12, difficulty: 'HARD', shortAnswers: true }));
  });
});

describe('uploading notes from the quiz form (E12-04)', () => {
  it('uploads a new lecture file to the module and shows it while it is read', async () => {
    const calls: string[] = [];
    let uploaded = false;
    mockFetch((url, init) => {
      calls.push(`${init?.method ?? 'GET'} ${url}`);
      if (url.includes('/materials/upload-url')) return [200, { url: 'http://storage/put', method: 'PUT', headers: {}, key: 'k1' }];
      if (url === 'http://storage/put') { uploaded = true; return [200, {}]; }
      if (url.endsWith('/api/modules/m1/materials') && init?.method === 'POST') return [201, { id: 'mat9', title: 'Lecture 07' }];
      if (url.includes('/api/materials/indexes')) return [200, uploaded ? [{ materialId: 'mat9', status: 'INDEXING', pages: 0, chunks: 0, error: null, indexedAt: null }] : []];
      if (url.includes('/api/materials')) return [200, uploaded ? [{ id: 'mat9', title: 'Lecture 07' }] : []];
      return [200, []];
    });
    renderWithProviders(<QuizGenerator moduleId="m1" />);
    expect(await screen.findByText(/No notes of this module are ready yet/)).toBeInTheDocument();
    const file = new File(['%PDF-1.4'], 'lecture7.pdf', { type: 'application/pdf' });
    fireEvent.change(screen.getByLabelText('Upload lecture notes'), { target: { files: [file] } });
    await waitFor(() => expect(calls).toContain('POST /api/modules/m1/materials'));
    expect(await screen.findByText(/Lecture 07 · reading…/)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Generate quiz/ })).toBeDisabled();
  });
});

describe('ask my notes (E12-07)', () => {
  it('shows the answer with cited sources, or not found', async () => {
    mockFetch((url, init) => {
      if (url.includes('/api/notes/ask')) {
        const q = JSON.parse(String(init?.body)).question as string;
        return [200, q.includes('photosynthesis')
          ? { found: false, answer: "I couldn't find this in your notes.", mode: 'NONE', sources: [] }
          : { found: true, answer: 'A foreign key links two tables [S1].', mode: 'EXTRACTIVE', sources: [{ label: 'S1', materialId: 'mat1', title: 'Lecture 05', moduleCode: 'IT2040', pageFrom: 2, pageTo: 2, snippet: 'A foreign key is a column...', similarity: 0.4, cited: true }] }];
      }
      return [200, [module]];
    });
    renderWithProviders(<AskNotesPage />);
    fireEvent.change(screen.getByLabelText('Your question'), { target: { value: 'What is a foreign key?' } });
    fireEvent.click(screen.getByRole('button', { name: 'Ask' }));
    expect(await screen.findByText('Quoted from your notes')).toBeInTheDocument();
    expect(screen.getByText('IT2040 · p. 2')).toBeInTheDocument();
    expect(screen.getAllByRole('button', { name: 'S1' }).length).toBeGreaterThan(0);
    fireEvent.change(screen.getByLabelText('Your question'), { target: { value: 'How does photosynthesis work?' } });
    fireEvent.click(screen.getByRole('button', { name: 'Ask' }));
    expect(await screen.findByText('Not found in your notes')).toBeInTheDocument();
  });
});
