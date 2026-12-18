import type { ReactNode } from 'react';
import { renderHook, screen, waitFor, within } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { Route, Routes } from 'react-router-dom';
import userEvent from '@testing-library/user-event';
import { renderWithProviders, mockFetch } from '@/test/utils';
import { isoDate } from '@/lib/format';
import { streak, type Habit, type PersonalTask, type ShoppingItem } from './api';
import { PersonalTasksPage } from './pages/PersonalTasksPage';
import { RoutinesPage } from './pages/RoutinesPage';
import { HabitsPage } from './pages/HabitsPage';
import { ShoppingPage } from './pages/ShoppingPage';
import { ListPage } from './pages/ListPage';
import { useListNav } from './lists';
import { useAuthStore } from '@/stores/authStore';

function Providers({ children }: { children: ReactNode }) {
  return <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>{children}</QueryClientProvider>;
}

afterEach(() => vi.restoreAllMocks());

const body = (call: unknown[] | undefined) => JSON.parse(String((call![1] as RequestInit).body));

describe('personal', () => {
  it('counts a streak up to today, or up to yesterday before today is checked', () => {
    expect(streak(['2026-12-12', '2026-12-13', '2026-12-14'], '2026-12-14')).toBe(3);
    expect(streak(['2026-12-12', '2026-12-13'], '2026-12-14')).toBe(2);
    expect(streak(['2026-12-10', '2026-12-14'], '2026-12-14')).toBe(1);
    expect(streak([], '2026-12-14')).toBe(0);
  });

  it('lists to-dos, switches views and ticks one off', async () => {
    const todo: PersonalTask = { id: 'p1', title: 'Pay water bill', notes: null, category: 'HOME', dueDate: isoDate(), dueTime: '18:00:00', reminderMinutes: 30, estimateMinutes: 15, done: false, completedAt: null, overdue: false };
    const fetch = mockFetch((url) => {
      if (url.includes('/stats')) return [200, { pending: 3, overdue: 1, doneToday: 0, doneThisWeek: 4, completionRate: 57, days: [] }];
      if (url.includes('/done')) return [200, { ...todo, done: true }];
      return [200, [todo]];
    });
    renderWithProviders(<PersonalTasksPage />);
    expect(await screen.findByText('Pay water bill')).toBeInTheDocument();
    expect(screen.getByText('Today 18:00')).toBeInTheDocument();
    expect(screen.getByLabelText('Has a reminder')).toBeInTheDocument();
    expect(screen.getByText('57%')).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Mark Pay water bill done' }));
    await waitFor(() => expect(body(fetch.mock.calls.find(([u]) => String(u).includes('/p1/done')))).toEqual({ done: true }));
    await userEvent.click(screen.getByRole('tab', { name: 'Completed' }));
    await waitFor(() => expect(fetch.mock.calls.some(([u]) => String(u).includes('view=done'))).toBe(true));
  });

  it('checks a routine step for today', async () => {
    const fetch = mockFetch((url) => {
      if (url.includes('/today')) return [200, [{ id: 'i1', routineId: 'r1', name: 'Morning routine', timeOfDay: 'MORNING', date: isoDate(), done: false, progress: 50,
        steps: [{ id: 's1', title: 'Drink water', done: true }, { id: 's2', title: 'Stretch', done: false }] }]];
      if (url.includes('/steps/')) return [200, {}];
      return [200, [{ id: 'r1', name: 'Morning routine', timeOfDay: 'MORNING', days: [1, 2, 3, 4, 5], durationMinutes: 20, steps: [{ id: 's1', title: 'Drink water' }, { id: 's2', title: 'Stretch' }], active: true, completionRate: 80 }]];
    });
    renderWithProviders(<RoutinesPage />);
    const stretch = await screen.findByRole('checkbox', { name: 'Stretch' });
    expect(screen.getByRole('checkbox', { name: 'Drink water' })).toBeChecked();
    await userEvent.click(stretch);
    await waitFor(() => expect(body(fetch.mock.calls.find(([u]) => String(u).endsWith('/api/routine-instances/i1/steps/s2')))).toEqual({ done: true }));
    expect(await screen.findByText(/Morning, 20 min - Mon, Tue, Wed, Thu, Fri - 2 steps/)).toBeInTheDocument();
  });

  it('checks in a habit for today and shows streaks', async () => {
    const habit: Habit = { id: 'h1', name: 'Read 20 pages', color: '#10b981', targetPerWeek: 5, currentStreak: 4, bestStreak: 9, doneToday: false, thisWeek: 3, checkins: [isoDate()], archived: false };
    const fetch = mockFetch((url) => (url.includes('/check') ? [200, { ...habit, doneToday: true }] : [200, [habit]]));
    renderWithProviders(<HabitsPage />);
    expect(await screen.findByText('Read 20 pages')).toBeInTheDocument();
    expect(screen.getByText('Best 9')).toBeInTheDocument();
    expect(screen.getByText('3 of 5 this week')).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Check in Read 20 pages for today' }));
    await waitFor(() => expect(body(fetch.mock.calls.find(([u]) => String(u).includes('/h1/check')))).toEqual({ date: isoDate(), done: true }));
  });

  it('asks for the price when an item is ticked and records the expense', async () => {
    const rice: ShoppingItem = { id: 'x1', name: 'Rice 5 kg', quantity: '1', kind: 'GROCERY', estimatedPrice: 1450, bought: false, boughtAt: null, price: null, transactionId: null, categoryName: null };
    const fetch = mockFetch((url) => (url.includes('/buy') ? [200, { ...rice, bought: true, price: 1500, transactionId: 't1', categoryName: 'Food' }] : [200, [rice]]));
    renderWithProviders(<ShoppingPage />);
    await userEvent.click(await screen.findByRole('checkbox', { name: 'Bought Rice 5 kg' }));
    const dialog = await screen.findByRole('dialog');
    expect(within(dialog).getByText('Saved under Food in your default wallet')).toBeInTheDocument();
    const price = within(dialog).getByLabelText('Price paid (Rs.)');
    expect(price).toHaveValue(1450);
    await userEvent.clear(price);
    await userEvent.type(price, '1500');
    await userEvent.click(within(dialog).getByRole('button', { name: 'Save expense' }));
    await waitFor(() => expect(body(fetch.mock.calls.find(([u]) => String(u).includes('/x1/buy')))).toEqual({ price: 1500, recordExpense: true }));
  });
});

describe('personal - my own lists', () => {
  it('opens a list, adds a line and ticks it off', async () => {
    const calls: { url: string; method: string; body?: unknown }[] = [];
    let items = [{ id: 'i1', listId: 'l1', text: 'Atomic Habits', note: null, done: false }];
    mockFetch((url, init) => {
      const method = init?.method ?? 'GET';
      calls.push({ url, method, body: init?.body ? JSON.parse(String(init.body)) : undefined });
      if (url.endsWith('/api/lists/l1') && method === 'GET') return [200, { id: 'l1', name: 'Books to read', icon: 'book', itemCount: 1, openCount: 1 }];
      if (url.endsWith('/api/lists/l1/items') && method === 'GET') return [200, items];
      if (url.endsWith('/api/lists/l1/items') && method === 'POST') {
        items = [...items, { id: 'i2', listId: 'l1', text: 'Deep Work', note: null, done: false }];
        return [201, items[1]];
      }
      if (url.includes('/api/lists/l1/items/i1') && method === 'PUT') return [200, { ...items[0], done: true }];
      return [200, []];
    });
    renderWithProviders(<Routes><Route path="/lists/:id" element={<ListPage />} /></Routes>, { route: '/lists/l1' });
    expect(await screen.findByRole('heading', { name: 'Books to read' })).toBeInTheDocument();
    expect(await screen.findByText('Atomic Habits')).toBeInTheDocument();

    await userEvent.type(screen.getByLabelText('Add to the list'), 'Deep Work');
    await userEvent.click(screen.getByRole('button', { name: 'Add' }));
    await waitFor(() => expect(calls.some((c) => c.method === 'POST' && (c.body as { text: string }).text === 'Deep Work')).toBe(true));

    await userEvent.click(screen.getByRole('button', { name: 'Mark Atomic Habits as done' }));
    await waitFor(() => expect(calls.some((c) => c.method === 'PUT' && (c.body as { done: boolean }).done === true)).toBe(true));
  });

  it('shows each list in the menu under Personal', async () => {
    useAuthStore.getState().setSession({ accessToken: 't', refreshToken: 'r', expiresIn: 900 });
    mockFetch(() => [200, [{ id: 'l1', name: 'Packing list', icon: 'plane', itemCount: 3, openCount: 2 }]]);
    const { result } = renderHook(() => useListNav(), { wrapper: Providers });
    await waitFor(() => expect(result.current).toHaveLength(1));
    expect(result.current[0]).toMatchObject({ to: '/lists/l1', label: 'Packing list', section: 'personal', description: '2 still to do' });
    useAuthStore.getState().clear();
  });
});
