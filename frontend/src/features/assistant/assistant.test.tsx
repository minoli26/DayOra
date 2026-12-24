import { act, fireEvent, screen, waitFor } from '@testing-library/react';
import { mockFetch, renderWithProviders } from '@/test/utils';
import { AssistantPage } from './pages/AssistantPage';
import type { Conversation } from './api';

afterEach(() => vi.restoreAllMocks());

const empty: Conversation = {
  messages: [], usage: { aiEnabled: true, used: 3, limit: 60, cached: 1 },
  suggestions: ['Can I afford headphones for Rs. 8,500?', 'What is due this week?'],
};

describe('assistant (E27)', () => {
  it('sends a suggested question and shows the answer with its sources', async () => {
    const sent: unknown[] = [];
    mockFetch((url, init) => {
      if (url.endsWith('/api/assistant/chat')) {
        sent.push(JSON.parse(String(init?.body)));
        return [200, {
          reply: { id: 'a1', role: 'ASSISTANT', content: 'Yes, you can afford headphones for Rs. 8,500.', source: 'AI', tools: ['affordability'], createdAt: '2026-12-23T10:00:00Z', actions: [] },
          usage: { aiEnabled: true, used: 4, limit: 60, cached: 1 },
        }];
      }
      return url.endsWith('/api/assistant') ? [200, empty] : [404, {}];
    });
    renderWithProviders(<AssistantPage />, { route: '/assistant' });
    expect(await screen.findByText('3 of 60 AI answers used today')).toBeInTheDocument();
    fireEvent.click(screen.getAllByRole('button', { name: 'Can I afford headphones for Rs. 8,500?' })[0]);
    expect(await screen.findByText('Yes, you can afford headphones for Rs. 8,500.')).toBeInTheDocument();
    expect(sent).toEqual([{ message: 'Can I afford headphones for Rs. 8,500?' }]);
    expect(screen.getByText('Affordability check')).toBeInTheDocument();
    expect(screen.getByText('4 of 60 AI answers used today')).toBeInTheDocument();
  });

  it('shows the answer while it is written', async () => {
    let feed!: ReadableStreamDefaultController<Uint8Array>;
    const send = (event: string, data: unknown) => act(async () => { feed.enqueue(new TextEncoder().encode(`event:${event}\ndata:${JSON.stringify(data)}\n\n`)); });
    vi.spyOn(globalThis, 'fetch').mockImplementation(async (url) => (String(url).endsWith('/chat/stream')
      ? new Response(new ReadableStream<Uint8Array>({ start(c) { feed = c; } }), { status: 200 })
      : new Response(JSON.stringify(empty), { status: 200 })));
    renderWithProviders(<AssistantPage />, { route: '/assistant' });
    fireEvent.click((await screen.findAllByRole('button', { name: 'What is due this week?' }))[0]);
    expect(await screen.findByText('Thinking…')).toBeInTheDocument();
    await send('text', { text: 'Your essay ' });
    await send('text', { text: 'is due' });
    expect(await screen.findByText('Your essay is due')).toBeInTheDocument();
    expect(screen.getByText('Writing…')).toBeInTheDocument();
    await send('done', { reply: { id: 'a1', role: 'ASSISTANT', content: 'Your essay is due on Friday.', source: 'AI', tools: ['deadlines'], createdAt: '', actions: [] }, usage: empty.usage });
    expect(await screen.findByText('Your essay is due on Friday.')).toBeInTheDocument();
    expect(screen.queryByText('Your essay is due')).not.toBeInTheDocument();
  });

  it('says so when the connection breaks, and loads the conversation again', async () => {
    let loads = 0;
    vi.spyOn(globalThis, 'fetch').mockImplementation(async (url) => {
      if (String(url).endsWith('/chat/stream')) return new Response('event:text\ndata:{"text":"Your"}\n\n', { status: 200 });
      loads += 1;
      return new Response(JSON.stringify(empty), { status: 200 });
    });
    renderWithProviders(<AssistantPage />, { route: '/assistant' });
    fireEvent.click((await screen.findAllByRole('button', { name: 'What is due this week?' }))[0]);
    expect(await screen.findByText(/connection was interrupted/)).toBeInTheDocument();
    await waitFor(() => expect(loads).toBe(2));
  });

  it('saves a proposed change only after Confirm', async () => {
    const confirmed: string[] = [];
    mockFetch((url) => {
      if (url.endsWith('/confirm')) {
        confirmed.push(url);
        return [200, { id: 'x1', kind: 'ADD_EXPENSE', summary: 'Add expense Rs. 450 · Lunch', status: 'DONE', resultId: 't1' }];
      }
      return url.endsWith('/api/assistant') ? [200, {
        ...empty, usage: { aiEnabled: false, used: 0, limit: 60, cached: 0 },
        messages: [
          { id: 'u1', role: 'USER', content: 'Add expense Rs. 450 for lunch', source: null, tools: [], createdAt: '', actions: [] },
          { id: 'a1', role: 'ASSISTANT', content: 'Proposed: Add expense Rs. 450 · Lunch.', source: 'RULES', tools: ['add-expense'], createdAt: '', actions: [{ id: 'x1', kind: 'ADD_EXPENSE', summary: 'Add expense Rs. 450 · Lunch', status: 'PENDING', resultId: null }] },
        ],
      }] : [404, {}];
    });
    renderWithProviders(<AssistantPage />, { route: '/assistant' });
    expect(await screen.findByText('Quick answers from your own data')).toBeInTheDocument();
    expect(confirmed).toHaveLength(0);
    fireEvent.click(screen.getByRole('button', { name: 'Confirm' }));
    await waitFor(() => expect(screen.getByText('Saved')).toBeInTheDocument());
    expect(confirmed[0]).toContain('/api/assistant/actions/x1/confirm');
  });
});
