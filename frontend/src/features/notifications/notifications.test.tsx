import { act, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { QueryClient } from '@tanstack/react-query';
import { mockFetch, renderWithProviders } from '@/test/utils';
import { useAuthStore } from '@/stores/authStore';
import type { Alarm, AppNotification, NotificationPreferences } from './api';
import { applyLiveUpdate, dueAt, foldBudgetAlerts, repeatLabel, untilLabel } from './utils';
import { keyBytes } from './push';
import { AlarmRinger } from './components/AlarmRinger';
import { ItemReminders } from './components/ItemReminders';
import { NotificationBell } from './components/NotificationBell';
import { NotificationsPage } from './pages/NotificationsPage';
import { ClockPage } from './pages/ClockPage';

const note: AppNotification = {
  id: 'n1', type: 'REMINDER', severity: 'INFO', title: 'Viva', message: 'Starts in 1 hour', link: '/calendar?date=2026-12-21',
  read: false, createdAt: '2026-12-19T04:00:00Z', sourceType: 'REMINDER', sourceId: 'r1',
};
const alarm: Alarm = {
  id: 'a1', label: 'Wake up', time: '06:30:00', days: [1, 2, 3, 4, 5], sound: 'CLASSIC', urgent: true, enabled: true,
  nextAt: '2026-12-21T01:00:00Z', snoozedUntil: null,
};
const prefs: NotificationPreferences = {
  quietEnabled: true, quietFollowsSleep: true, quietStart: '23:00:00', quietEnd: '06:00:00', dailySummary: false, summaryTime: '07:00:00',
  types: [{ type: 'BILL_REMINDER', label: 'Bill reminders', description: 'Bills due', enabled: true, push: true, email: false }],
};
const body = (init?: RequestInit) => JSON.parse(String(init?.body));

describe('notification utils', () => {
  it('describes repeats and waiting time', () => {
    expect(repeatLabel([])).toBe('Once');
    expect(repeatLabel([5, 1, 2, 3, 4])).toBe('Weekdays');
    expect(repeatLabel([3, 1])).toBe('Mon, Wed');
    expect(untilLabel('2026-12-19T10:30:00Z', Date.parse('2026-12-19T03:00:00Z'))).toBe('in 7 h 30 min');
    expect(untilLabel('2026-12-21T03:00:00Z', Date.parse('2026-12-19T03:00:00Z'))).toBe('in 2 d');
  });

  it('rings only inside the first minute and prefers a snooze', () => {
    const at = Date.parse(alarm.nextAt!);
    expect(dueAt(alarm, at - 1)).toBeNull();
    expect(dueAt(alarm, at + 5000)).toBe(alarm.nextAt);
    expect(dueAt(alarm, at + 61_000)).toBeNull();
    expect(dueAt({ ...alarm, enabled: false }, at)).toBeNull();
    expect(dueAt({ ...alarm, enabled: false, snoozedUntil: alarm.nextAt }, at)).toBe(alarm.nextAt);
  });

  it('refreshes the data a live update is about', () => {
    const qc = new QueryClient();
    const spy = vi.spyOn(qc, 'invalidateQueries');
    applyLiveUpdate(qc, 'FINANCE');
    expect(spy).toHaveBeenCalledWith({ queryKey: ['wallets'] });
    spy.mockClear();
    applyLiveUpdate(qc, 'UNKNOWN');
    expect(spy).not.toHaveBeenCalled();
  });

  it('decodes the VAPID key', () => {
    expect([...keyBytes('-_8')]).toEqual([251, 255]);
  });
});

describe('notification centre', () => {
  it('shows the unread count and the list, and snoozes a reminder', async () => {
    const spy = mockFetch((url) => (url.includes('unread-count') ? [200, { count: 2 }]
      : url.includes('/snooze') ? [200, {}] : url.endsWith('/read') ? [204, undefined] : [200, [note]]));
    renderWithProviders(<NotificationBell />);
    await userEvent.click(await screen.findByRole('button', { name: 'Notifications, 2 unread' }));
    expect(await screen.findByText('Viva')).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: '1 h' }));
    expect(await screen.findByText('Snoozed (1 h)')).toBeInTheDocument();
    const call = spy.mock.calls.find(([u]) => String(u).includes('/api/reminders/r1/snooze'))!;
    expect(body(call[1])).toEqual({ minutes: 60 });
    expect(screen.getByRole('link', { name: 'See all' })).toHaveAttribute('href', '/notifications');
  });

  it('saves channels and quiet hours', async () => {
    const spy = mockFetch((_, init) => [200, init?.method === 'PUT' ? body(init) : prefs]);
    renderWithProviders(<NotificationsPage />, { route: '/notifications?tab=settings' });
    await userEvent.click(await screen.findByRole('checkbox', { name: 'Bill reminders: Email' }));
    expect(screen.getByLabelText('From')).toBeDisabled();
    await userEvent.click(screen.getByRole('switch', { name: /Same as my sleep time/ }));
    expect(screen.getByLabelText('From')).toBeEnabled();
    await userEvent.click(screen.getByRole('button', { name: 'Save' }));
    expect(await screen.findByText('Saved')).toBeInTheDocument();
    const put = spy.mock.calls.find(([, init]) => init?.method === 'PUT')!;
    expect(body(put[1])).toMatchObject({ quietFollowsSleep: false, types: [{ type: 'BILL_REMINDER', email: true }] });
  });
});

describe('reminders on an item', () => {
  it('adds a second offset next to the existing one', async () => {
    const saved = { id: 'r1', itemId: 'CUSTOM:e1', title: 'Viva', offsetMinutes: 60, eventAt: '', fireAt: '', snoozedUntil: null };
    const spy = mockFetch((_, init) => [200, init?.method === 'PUT' ? [saved, { ...saved, id: 'r2', offsetMinutes: 1440 }] : [saved]]);
    renderWithProviders(<ItemReminders moduleId="CUSTOM:e1" />);
    await waitFor(() => expect(screen.getByRole('button', { name: '1 hour before' })).toHaveAttribute('aria-pressed', 'true'));
    await userEvent.click(screen.getByRole('button', { name: '1 day before' }));
    await waitFor(() => expect(screen.getByRole('button', { name: '1 day before' })).toHaveAttribute('aria-pressed', 'true'));
    expect(body(spy.mock.calls.find(([, i]) => i?.method === 'PUT')![1])).toEqual({ itemId: 'CUSTOM:e1', offsets: [60, 1440] });
  });
});

describe('alarms', () => {
  it('creates a repeating alarm', async () => {
    const spy = mockFetch((_, init) => (init?.method === 'POST' ? [201, alarm] : [200, []]));
    renderWithProviders(<ClockPage />);
    expect(await screen.findByText('No alarms yet')).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'New alarm' }));
    await userEvent.click(screen.getByRole('button', { name: 'Sat' }));
    await userEvent.selectOptions(screen.getByLabelText('Sound'), 'CHIME');
    await userEvent.click(screen.getByRole('button', { name: 'Save' }));
    await waitFor(() => expect(spy.mock.calls.some(([, i]) => i?.method === 'POST')).toBe(true));
    expect(body(spy.mock.calls.find(([, i]) => i?.method === 'POST')![1]))
      .toMatchObject({ time: '07:00', days: [6], sound: 'CHIME', urgent: true });
  });

  it('rings in the open app once and can be snoozed', async () => {
    const due = { ...alarm, nextAt: new Date(Date.now() - 1000).toISOString() };
    const spy = mockFetch(() => [200, [due]]);
    act(() => useAuthStore.setState({ accessToken: 't' }));
    renderWithProviders(<AlarmRinger><p>page</p></AlarmRinger>);
    expect(await screen.findByRole('dialog')).toHaveTextContent('Wake up');
    await userEvent.click(screen.getByRole('button', { name: 'Snooze 5 min' }));
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
    expect(spy.mock.calls.some(([u]) => String(u).includes('/api/alarms/a1/snooze'))).toBe(true);
    act(() => useAuthStore.setState({ accessToken: null }));
  });
});

describe('foldBudgetAlerts', () => {
  const n = (id: string, type: string, title: string): AppNotification => ({
    id, type, title, severity: 'WARNING', message: '', link: null, read: false, createdAt: '2026-12-23T10:00:00Z', sourceType: null, sourceId: null,
  });

  it('keeps the newest alert per budget and folds the older ones under it', () => {
    const entries = foldBudgetAlerts([
      n('1', 'INSIGHT', 'Busy week ahead'),
      n('2', 'BUDGET_ALERT', 'Food budget exceeded'),
      n('3', 'BUDGET_ALERT', 'Food budget 80% used'),
      n('4', 'BUDGET_ALERT', 'Transport budget 50% used'),
      n('5', 'BUDGET_ALERT', 'Food budget 50% used'),
    ]);
    expect(entries.map((e) => e.n.id)).toEqual(['1', '2', '4']);
    expect(entries[1].older.map((o) => o.id)).toEqual(['3', '5']);
    expect(entries[2].older).toEqual([]);
  });
});
